package de.omegazirkel.risingworld.tools.ui;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.Timer;
import net.risingworld.api.World;
import net.risingworld.api.events.player.PlayerKeyEvent;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.objects.Npc;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UITextField;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.utils.Key;
import net.risingworld.api.utils.Quaternion;
import net.risingworld.api.utils.Vector3d;

/** Server-thread only. The owner checks access and commits a copy of the proposed transform. */
public final class NpcPositioningOverlay extends OverlayBackPanel {
    private static final Map<Long, NpcPositioningOverlay> sessions = new HashMap<>();
    private static final String MOVE = "oz.tools.npc.moveStep";
    private static final String TURN = "oz.tools.npc.rotationStep";
    private final long id;
    private final Npc npc;
    private final BooleanSupplier authorized;
    private final BiPredicate<Vector3d, Quaternion> save;
    private final Runnable cancelled;
    private final Vector3d origin;
    private final Quaternion orientation;
    private final boolean wasStatic;
    private final boolean hadEscape;
    private final Timer monitor;
    private final OZUIElement panel = new OZUIElement();
    private final UILabel values = new UILabel("");
    private final UILabel status = new UILabel("");
    private final UITextField movement;
    private final UITextField rotation;
    private Vector3d position;
    private Quaternion facing;
    private float step;
    private float degrees;
    private boolean busy;
    private final NpcEditSession session = new NpcEditSession(this::finish);

    public static boolean open(Player player, Npc npc, BooleanSupplier authorized,
            BiPredicate<Vector3d, Quaternion> save, Runnable cancelled) {
        if (player == null || !player.isConnected() || npc == null || npc.isDead()
                || isEditing(npc.getGlobalID()) || forPlayer(player) != null || !authorized.getAsBoolean()) return false;
        var editor = new NpcPositioningOverlay(player, npc, authorized, save, cancelled);
        sessions.put(editor.id, editor);
        try {
            npc.setStatic(true);
            if (!editor.hadEscape) player.registerKeys(Key.Escape);
            player.addUIElement(editor, UITarget.Modal);
            editor.monitor.start();
            return true;
        } catch (RuntimeException ex) {
            report(ex);
            editor.session.cancel();
            return false;
        }
    }

    private static NpcPositioningOverlay forPlayer(Player player) {
        for (var session : sessions.values()) if (session.uiPlayer == player) return session;
        return null;
    }

    public static boolean isEditing(long npcId) { return sessions.containsKey(npcId); }

    public static void cancelNpc(long npcId) {
        var editor = sessions.get(npcId);
        if (editor != null) editor.session.cancel();
    }

    public static void cancel(Player player) {
        var editor = forPlayer(player);
        if (editor != null) editor.session.cancel();
    }

    public static void cancelAll() {
        for (var editor : List.copyOf(sessions.values())) editor.session.cancel();
    }

    public static void keyPressed(PlayerKeyEvent event) {
        if (event.isPressed() && event.getKey() == Key.Escape) cancel(event.getPlayer());
    }

    public static void fieldChanged(PlayerUITextFieldChangeEvent event) {
        var s = forPlayer(event.getPlayer());
        if (s == null || !s.session.active()) return;
        if (event.getUITextField() == s.movement) s.update(true, event.getNewText());
        if (event.getUITextField() == s.rotation) s.update(false, event.getNewText());
    }

    private NpcPositioningOverlay(Player player, Npc npc, BooleanSupplier authorized,
            BiPredicate<Vector3d, Quaternion> save, Runnable cancelled) {
        super(player);
        this.npc = npc;
        this.authorized = authorized;
        this.save = save;
        this.cancelled = cancelled;
        id = npc.getGlobalID();
        origin = new Vector3d(npc.getPosition64());
        orientation = new Quaternion(npc.getRotation());
        wasStatic = npc.isStatic();
        hadEscape = player.isKeyRegistered(Key.Escape, false);
        monitor = new Timer(1f, 1f, -1, this::checkSession);
        var settings = OZTools.playerSettings();
        step = settings.getFloat(player.getDbID(), MOVE).filter(v -> valid(v, true)).orElse(1f);
        degrees = settings.getFloat(player.getDbID(), TURN).filter(v -> valid(v, false)).orElse(15f);
        movement = new UITextField(Float.toString(step));
        rotation = new UITextField(Float.toString(degrees));
        build();
        position = new Vector3d(origin);
        facing = new Quaternion(orientation);
        display();
    }

    private boolean checkSession() {
        if (!session.active()) return false;
        try {
            if (uiPlayer.isConnected() && World.getNpc(id) != null && !npc.isDead()
                    && authorized.getAsBoolean() && attached())
                return true;
        } catch (RuntimeException ex) { report(ex); }
        session.cancel();
        return false;
    }

    static boolean valid(float value, boolean move) {
        return Float.isFinite(value) && value >= 0.001f && value <= (move ? 100f : 360f);
    }

    static float parse(String raw, boolean move) {
        try {
            String text = raw == null ? "" : raw.trim().replace(',', '.');
            if (!text.matches("[0-9]*[.]?[0-9]+")) return Float.NaN;
            float value = Float.parseFloat(text);
            if (valid(value, move)) return value;
        } catch (NumberFormatException ignored) { }
        return Float.NaN;
    }

    private void update(boolean move, String raw) {
        float value = parse(raw, move);
        if (Float.isFinite(value) && value != (move ? step : degrees)) {
            OZTools.playerSettings().setFloat(uiPlayer.getDbID(), move ? MOVE : TURN, value);
        }
        if (move) step = value;
        else degrees = value;
        status.setText(Float.isFinite(value) ? "" : text("invalid"));
    }

    private void change(boolean move, Runnable action) {
        if (!session.active() || busy) return;
        busy = true;
        (move ? movement : rotation).getCurrentText(uiPlayer, raw -> {
            busy = false;
            if (!checkSession()) return;
            try {
                update(move, raw);
                if (Float.isFinite(move ? step : degrees)) action.run();
            } catch (RuntimeException ex) {
                report(ex);
                session.cancel();
            }
        });
    }

    private void apply(Vector3d target, Quaternion direction) {
        position = new Vector3d(target);
        facing = new Quaternion(direction);
        npc.setPosition(position);
        npc.setRotation(facing);
        display();
    }

    static Quaternion yaw(Quaternion rotation, float degrees) {
        double half = Math.toRadians(degrees) / 2;
        return new Quaternion(0, (float) Math.sin(half), 0, (float) Math.cos(half)).multLocal(rotation);
    }

    private void display() {
        values.setText(String.format(Locale.ROOT, "%s  %.3f / %.3f / %.3f%n%s  %.4f / %.4f / %.4f / %.4f",
                text("xyz"), position.x, position.y, position.z, text("xyzw"), facing.x, facing.y, facing.z, facing.w));
    }

    private void commit() {
        try {
            if (session.save(() -> save.test(new Vector3d(position), new Quaternion(facing)))) return;
        } catch (RuntimeException ex) { report(ex); }
        if (session.active()) status.setText(text("failed"));
    }

    private boolean attached() {
        return java.util.Arrays.asList(uiPlayer.getAllUIElements(true)).contains(this);
    }

    private void closeModal() {
        // The monitor can also end a session after another window replaced this one.
        if (!uiPlayer.isConnected() || !attached()) return;
        safely(() -> uiPlayer.removeUIElement(this));
        safely(uiPlayer::closeAllActiveUIWindows);
        safely(() -> uiPlayer.setMouseCursorVisible(false));
    }

    private void finish(boolean committed) {
        try {
            safely(monitor::kill);
            if (!committed) {
                safely(() -> npc.setPosition(origin));
                safely(() -> npc.setRotation(orientation));
            }
            safely(() -> npc.setStatic(wasStatic));
            if (!hadEscape) safely(() -> uiPlayer.unregisterKeys(Key.Escape));
            safely(this::closeModal);
            if (!committed) safely(cancelled);
        } finally {
            sessions.remove(id, this);
        }
    }

    private static void safely(Runnable action) {
        try { action.run(); } catch (RuntimeException ex) { report(ex); }
    }

    private static void report(RuntimeException ex) {
        OZTools.logger().error("NPC positioning: " + ex);
    }

    private String text(String key) {
        return I18n.getInstance(OZTools.name).get("tc.positioning." + key, uiPlayer);
    }

    private void build() {
        for (var input : List.of(movement, rotation)) {
            input.setMaxCharacters(16);
            input.setReadOnly(false);
            input.setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
            input.setBorder(1);
            input.setBorderColor(UITheme.color("separator.secondary", 0x5E4A25FF));
            input.setFontColor(UITheme.color("input.text", 0xFFFFFFFF));
        }
        setBackgroundColor(0x00000000);
        panel.setPivot(Pivot.UpperLeft);
        panel.setPosition(20, 48, false);
        panel.setSize(416, 404, false);
        UITheme.applyBackground(panel, "container.background", 0x141414EF);
        addChild(panel);
        place(new UILabel(text("title")), 12, 8, 320, 28);
        button("close", 362, 6, 42, session::cancel);
        place(values, 12, 40, 396, 52);
        place(new UILabel(text("move")), 12, 98, 250, 30);
        place(movement, 270, 96, 130, 32);
        for (int i = 0; i < 6; i++) {
            int axis = i / 2;
            int sign = i % 2 == 0 ? -1 : 1;
            button("axis" + i, 12 + i * 66, 138, 60, () -> change(true, () -> {
                Vector3d next = new Vector3d(position);
                if (axis == 0) next.x += sign * step;
                if (axis == 1) next.y += sign * step;
                if (axis == 2) next.z += sign * step;
                apply(next, facing);
            }));
        }
        place(new UILabel(text("turn")), 12, 186, 250, 30);
        place(rotation, 270, 184, 130, 32);
        button("left", 12, 224, 190, () -> change(false, () -> apply(position, yaw(facing, -degrees))));
        button("right", 210, 224, 190, () -> change(false, () -> apply(position, yaw(facing, degrees))));
        button("copy", 12, 268, 388, () -> apply(uiPlayer.getPosition64(), uiPlayer.getRotation()));
        button("reset", 12, 312, 156, () -> apply(origin, orientation));
        button("save", 176, 312, 108, this::commit);
        button("cancel", 292, 312, 108, session::cancel);
        place(status, 12, 350, 390, 48);
    }

    private void button(String key, int x, int y, int width, Runnable action) {
        var button = AdvancedButtonFactory.defaultButton(text(key), event -> {
            if (event.getPlayer() != uiPlayer || !session.active()) return;
            if (key.equals("close") || key.equals("cancel")) { action.run(); return; }
            if (busy || !checkSession()) return;
            try { action.run(); }
            catch (RuntimeException ex) { report(ex); session.cancel(); }
        });
        place(button, x, y, width, 34);
    }

    private void place(UIElement element, int x, int y, int width, int height) {
        element.setPivot(Pivot.UpperLeft);
        element.setPosition(x, y, false);
        element.setSize(width, height, false);
        panel.addChild(element);
    }
}
