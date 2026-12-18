package de.omegazirkel.risingworld.tools.ui;

import com.google.gson.JsonObject;
import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.events.player.ui.PlayerUIElementDropItemEvent;
import net.risingworld.api.objects.Inventory;
import net.risingworld.api.objects.Inventory.SlotType;
import net.risingworld.api.objects.Item;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UITextField;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.StyleKeyword;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

/** A native inventory drop notification only selects the item. The result is a detached snapshot. */
public final class ItemInspectorPanel extends OZUIElement {
    private static final String INVENTORY_OPEN = "tools.inspector.inventoryOpen";
    private static final String PANEL = "tools.inspector.panel";
    private static final String RESULT = "tools.inspector.result";

    private final Player owner;
    private final UIElement dropSlot;
    private final UILabel selectionLabel;
    private final AdvancedButton inspect;
    private Item selected;
    private int slot;
    private SlotType slotType;

    static boolean isInventoryOpen(Player player) {
        return player != null && Boolean.TRUE.equals(player.getAttribute(INVENTORY_OPEN));
    }

    public static void inventoryOpened(Player player) {
        if (player == null) return;
        player.setAttribute(INVENTORY_OPEN, Boolean.TRUE);
        refreshPreference(player);
    }

    public static void inventoryClosed(Player player) {
        if (player == null) return;
        player.deleteAttribute(INVENTORY_OPEN);
        remove(player, PANEL);
    }

    public static void clear(Player player) {
        if (player == null) return;
        inventoryClosed(player);
        remove(player, RESULT);
    }

    public static void refreshPreference(Player player) {
        if (player == null) return;
        remove(player, PANEL);
        if (!player.isConnected() || !ToolsPlayerPreferences.showItemInspector(player)) {
            remove(player, RESULT);
            return;
        }
        if (isInventoryOpen(player)) {
            ItemInspectorPanel panel = new ItemInspectorPanel(player);
            player.setAttribute(PANEL, panel);
            player.addUIElement(panel, UITarget.Inventory);
        }
    }

    private static void remove(Player player, String attribute) {
        Object previous = player.getAttribute(attribute);
        player.deleteAttribute(attribute);
        if (previous instanceof ItemInspectorPanel inspector) inspector.selected = null;
        if (previous instanceof UIElement element && player.isConnected()) player.removeUIElement(element);
    }

    private ItemInspectorPanel(Player player) {
        owner = player;
        // Match the optional WalletCurrencyHud's inventory column.
        setPivot(Pivot.LowerLeft);
        setPosition(78, 20.5f, true);
        style.marginTop.set(-8, Unit.Pixel);
        setSize(280, 68, false);
        setBorder(1);
        setBorderColor(UITheme.color("panel.border", 0xF2BF4099));
        UITheme.applyBackground(this, "panel.background", 0x000000DB);
        dropSlot = new UIElement() {
            @Override public void onDropItem(PlayerUIElementDropItemEvent event) {
                if (mayUse(event.getPlayer())) select(event);
            }
        };
        dropSlot.setPivot(Pivot.UpperLeft);
        dropSlot.setPosition(6, 6, false);
        dropSlot.setSize(55, 55, false);
        dropSlot.setDroppable(true);
        dropSlot.setTextTooltip(text("drop"));
        dropSlot.setBorder(1);
        dropSlot.setBorderColor(UITheme.color("container.border", 0xF2BF407A));
        dropSlot.setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
        dropSlot.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
        addChild(dropSlot);
        selectionLabel = new UILabel(text("drop"));
        selectionLabel.setPivot(Pivot.UpperLeft);
        selectionLabel.setPosition(66, 3, false);
        selectionLabel.setSize(204, 29, false);
        selectionLabel.setRichTextEnabled(false);
        selectionLabel.setTextWrap(true);
        selectionLabel.setFontSize(12);
        selectionLabel.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        addChild(selectionLabel);
        inspect = AdvancedButtonFactory.defaultButton(text("inspect"), event -> inspect(event.getPlayer()));
        inspect.setPivot(Pivot.UpperLeft);
        inspect.setPosition(66, 32, false);
        inspect.setSize(204, 29, false);
        addChild(inspect);
        enableInspect(false);
    }

    private String text(String key) {
        return I18n.getInstance(OZTools.name).get("tc.itemInspector." + key, owner);
    }

    private boolean mayUse(Player actor) {
        return actor != null && actor.getAttribute(PANEL) == this && actor.isConnected()
                && isInventoryOpen(actor) && ToolsPlayerPreferences.showItemInspector(actor);
    }

    private void select(PlayerUIElementDropItemEvent event) {
        slotType = event.getInventorySlotType();
        slot = event.getInventorySlot();
        selected = event.getItem();
        Item current = currentItem();
        if (current == null) {
            clearSelection();
            return;
        }
        dropSlot.style.backgroundImage.set(ItemInspection.icon(current));
        dropSlot.updateStyle();
        selectionLabel.setText(current.getLocalizedName(OZTools.getPlayerLanguage(owner)));
        enableInspect(true);
    }

    private Item currentItem() {
        Inventory inventory = owner.getInventory();
        if (inventory == null || selected == null || slotType == null || slot < 0
                || slot >= inventory.getSlotCount(slotType) || !selected.isValid()) return null;
        Item current = inventory.getItem(slot, slotType);
        // API Item.equals compares native handles, so an identical stack in a reused slot is rejected.
        return current != null && current.isValid() && selected.equals(current) ? current : null;
    }

    private void clearSelection() {
        selected = null;
        slotType = null;
        dropSlot.style.backgroundImage.set(StyleKeyword.None);
        dropSlot.updateStyle();
        selectionLabel.setText(text("stale"));
        enableInspect(false);
    }

    private void enableInspect(boolean enabled) {
        inspect.setClickable(enabled);
        inspect.setOpacity(enabled ? 1f : .45f);
    }

    private void inspect(Player actor) {
        if (!mayUse(actor)) return;
        Item current = currentItem();
        if (current == null) {
            clearSelection();
            return;
        }
        JsonObject snapshot = ItemInspection.capture(current, slot, slotType, OZTools.getPlayerLanguage(owner));
        OZTools.logger().debug("item-inspection " + snapshot);
        showResult(ItemInspection.describe(snapshot, this::text));
    }

    private void showResult(String description) {
        remove(owner, RESULT);
        OZUIElement panel = new OZUIElement();
        panel.setPivot(Pivot.MiddleCenter);
        panel.setPosition(50, 50, true);
        panel.setSize(62, 70, true);
        UITheme.applyBackground(panel, "panel.background", 0x000000DB);
        panel.setBorder(1);
        panel.setBorderColor(UITheme.color("panel.border", 0xF2BF4099));
        UILabel title = new UILabel(text("title"));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(4, 3, true);
        title.setSize(92, 9, true);
        title.setFont(Font.DefaultBold);
        title.setFontSize(19);
        title.setTextAlign(TextAnchor.MiddleLeft);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        panel.addChild(title);
        UITextField result = new UITextField(description);
        result.setMultiLine(true);
        result.setReadOnly(true);
        result.setFontSize(14);
        result.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        result.setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
        result.setPivot(Pivot.UpperLeft);
        result.setPosition(4, 14, true);
        result.setSize(92, 71, true);
        panel.addChild(result);
        AdvancedButton close = AdvancedButtonFactory.defaultButton(I18n.getInstance(OZTools.name).get("tc.btn.close", owner), event -> {
            if (event.getPlayer().getAttribute(RESULT) == panel) {
                remove(event.getPlayer(), RESULT);
            }
        });
        close.setPivot(Pivot.MiddleCenter);
        close.setPosition(50, 92, true);
        close.setSize(132, 28, false);
        panel.addChild(close);
        owner.setAttribute(RESULT, panel);
        owner.addUIElement(panel, UITarget.Modal);
    }
}
