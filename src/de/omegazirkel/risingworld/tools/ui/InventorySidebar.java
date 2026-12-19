package de.omegazirkel.risingworld.tools.ui;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.StyleKeyword;
import net.risingworld.api.ui.style.Unit;

/** Game-thread only. Register to show, unregister to hide. Panels own their height. */
public final class InventorySidebar extends UIElement {
    private static final String KEY = "oz.tools.inventorySidebar";
    private static final int GAP = 8;
    private record Panel(String id, int order, UIElement view) {}
    private final List<Panel> panels = new ArrayList<>();

    private InventorySidebar() {
        // UITarget.Inventory exposes the layer, but no inventoryContainer bounds.
        setPivot(Pivot.UpperLeft);
        setPosition(78, 20.5f, true);
        style.marginLeft.set(GAP, Unit.Pixel);
        style.width.set(280, Unit.Pixel);
        style.height.set(StyleKeyword.Auto);
        style.flexDirection.set(FlexDirection.Column);
        setPickable(false);
    }

    public static void register(Player player, String id, int order, UIElement view) {
        Objects.requireNonNull(view);
        if (id == null || id.isBlank()) throw new IllegalArgumentException("Missing panel id");
        if (!player.isConnected()) return;
        var sidebar = player.getAttribute(KEY) instanceof InventorySidebar current ? current : new InventorySidebar();
        for (Panel panel : sidebar.panels) {
            if (panel.id.equals(id) && panel.view == view && panel.order == order) return;
            if (panel.id.equals(id) || panel.view == view) throw new IllegalArgumentException("Duplicate panel " + id);
        }
        if (view.getParent() != null) throw new IllegalArgumentException("Panel already attached");
        view.style.position.set(Position.Relative);
        view.style.width.set(100, Unit.Percent);
        view.style.flexShrink.set(0);
        sidebar.panels.add(new Panel(id, order, view));
        sidebar.panels.sort(Comparator.comparingInt(Panel::order).thenComparing(Panel::id));
        sidebar.layoutPanels();
        if (sidebar.panels.size() == 1) {
            player.addUIElement(sidebar, UITarget.Inventory);
            player.setAttribute(KEY, sidebar);
        }
    }

    /** Identity check prevents a stale close from removing a replacement panel. */
    public static void unregister(Player player, UIElement view) {
        if (!(player.getAttribute(KEY) instanceof InventorySidebar sidebar)) return;
        if (!sidebar.panels.removeIf(panel -> panel.view == view)) return;
        sidebar.removeChild(view);
        if (sidebar.panels.isEmpty()) clear(player);
        else sidebar.layoutPanels();
    }

    public static void clear(Player player) {
        if (player == null || !(player.getAttribute(KEY) instanceof InventorySidebar sidebar)) return;
        player.deleteAttribute(KEY);
        if (player.isConnected()) player.removeUIElement(sidebar);
        sidebar.removeAllChilds();
        sidebar.panels.clear();
    }

    private void layoutPanels() {
        // The API only appends children. Detach the suffix once at the insertion point.
        boolean append = false;
        for (int i = 0; i < panels.size(); i++) {
            UIElement view = panels.get(i).view;
            view.style.marginTop.set(i == 0 ? 0 : GAP, Unit.Pixel);
            if (!append && view.getParent() != this) {
                while (getChildCount() > i) removeChild(getChilds().getLast());
                append = true;
            }
            if (append) addChild(view);
            view.updateStyle();
        }
    }
}
