package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import net.risingworld.api.Server;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.style.Align;
import net.risingworld.api.ui.style.DisplayStyle;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Justify;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.StyleKeyword;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;
import net.risingworld.api.ui.style.Wrap;

public class InventoryOverlayPanel extends OZUIElement {
    private static final String PLAYER_ATTRIBUTE = "tools.ui.inventoryOverlayPanel";
    private static final String MENU_ATTRIBUTE = "tools.ui.shortcutMenuPanel";
    private static final float WIDTH_WITH_LABEL = InventoryShortcutLayout.LABEL_WIDTH;
    private static final int LARGE_MENU_WIDTH_PERCENT = 95;
    private static final int ICONS_PER_ROW = 16;
    private static final int LABELS_PER_ROW = 12;
    private final AtomicBoolean activated = new AtomicBoolean();

    public static void show(Player player) {
        OZTools.dispatchPluginUiChange(() -> showInventoryPanel(player));
    }

    private static void showInventoryPanel(Player player) {
        if (player == null || !player.isConnected()) return;
        removeMenu(player);
        remove(player);
        if (!ToolsPlayerPreferences.showInventoryShortcuts(player)) return;
        List<MenuItem> buttons = PluginMenuManager.mainMenuItems(player);
        if (buttons.isEmpty()) {
            return;
        }
        InventoryOverlayPanel panel = new InventoryOverlayPanel(player, buttons, false);
        player.setAttribute(PLAYER_ATTRIBUTE, panel);
        player.addUIElement(panel, UITarget.Inventory);
    }

    public static void showMenu(Player player) {
        OZTools.dispatchPluginUiChange(() -> showShortcutMenu(player));
    }

    private static void showShortcutMenu(Player player) {
        if (player == null || !player.isConnected()) return;
        remove(player);
        player.hideInventory();
        removeMenu(player);
        List<MenuItem> buttons = PluginMenuManager.mainMenuItems(player);
        if (buttons.isEmpty()) return;
        InventoryOverlayPanel panel = new InventoryOverlayPanel(player, buttons, true);
        player.setAttribute(MENU_ATTRIBUTE, panel);
        player.addUIElement(panel, UITarget.Modal);
    }

    public static void remove(Player player) {
        if (player == null) return;
        // The player attribute can point to a panel from the previous plugin
        // class loader. UIElement belongs to the stable game API, so this
        // removes it without casting to our reloaded implementation class.
        removePanel(player, PLAYER_ATTRIBUTE);
    }

    public static void removeMenu(Player player) {
        if (player == null) return;
        removePanel(player, MENU_ATTRIBUTE);
    }

    private static void removePanel(Player player, String attribute) {
        Object panel = player.getAttribute(attribute);
        player.deleteAttribute(attribute);
        if (panel instanceof UIElement element) player.removeUIElement(element);
    }

    public static boolean isVisible(Player player) {
        return player != null && player.getAttribute(PLAYER_ATTRIBUTE) instanceof InventoryOverlayPanel;
    }

    public static void refreshAllVisible() {
        OZTools.dispatchPluginUiChange(InventoryOverlayPanel::refreshOnServerThread);
    }

    private static void refreshOnServerThread() {
        Player[] players = Server.getAllPlayers();
        if (players == null) {
            return;
        }
        for (Player player : players) {
            if (isVisible(player)) {
                showInventoryPanel(player);
            }
        }
    }

    private InventoryOverlayPanel(Player player, List<MenuItem> buttons, boolean modal) {
        setPivot(Pivot.UpperLeft);
        setSize(100, 100, true);
        setBackgroundColor(0, 0, 0, 0);
        setClickable(false);
        // The inventory target covers the item slots. A transparent element is
        // still pickable by default, even when it is not clickable.
        if (!modal) setPickable(false);

        boolean showLabel = ToolsPlayerPreferences.showInventoryShortcutLabels(player);
        int scale = modal ? ToolsPlayerPreferences.quickMenuScale(player) : 1;
        OZUIElement container = new OZUIElement();
        if (modal) attachMenu(player, container, buttons.size(), showLabel, scale);
        else attachInventory(player, container, buttons.size(), showLabel);

        Map<String, Integer> actionsPerPlugin = new HashMap<>();
        for (MenuItem item : buttons) {
            actionsPerPlugin.merge(item.getPluginName(), 1, Integer::sum);
        }
        for (MenuItem item : buttons) {
            AdvancedButton button = buttonElement(player, item, modal, scale, showLabel);
            button.setTextTooltip(shortcutTooltip(player, item, actionsPerPlugin.get(item.getPluginName()) > 1));
            container.addChild(button);
        }
    }

    private void attachInventory(Player player, OZUIElement grid, int count, boolean labels) {
        var layout = InventoryShortcutLayout.measure(count, labels,
                player.getScreenResolutionX(), player.getScreenResolutionY(), ToolsPlayerPreferences.alwaysAboveInventory(player));
        grid.setPickable(false);
        grid.style.flexDirection.set(FlexDirection.Row);
        grid.style.flexWrap.set(layout.above() ? Wrap.WrapReverse : Wrap.NoWrap);
        grid.style.justifyContent.set(layout.above() ? Justify.FlexStart : Justify.Center);
        grid.style.alignContent.set(Align.FlexStart);
        grid.style.height.set(StyleKeyword.Auto);
        grid.style.flexShrink.set(0);

        UIElement anchor = grid;
        if (layout.scroll()) {
            UIScrollView viewport = new UIScrollView(UIScrollView.ScrollViewMode.Vertical);
            viewport.setHorizontalScrollerVisibility(UIScrollView.ScrollerVisibility.Hidden);
            viewport.setVerticalScrollerVisibility(UIScrollView.ScrollerVisibility.Auto);
            viewport.setMouseWheelScrollSize(layout.rowHeight());
            viewport.style.height.set(16, Unit.Percent);
            grid.style.position.set(Position.Relative);
            grid.style.width.set(100, Unit.Percent);
            viewport.addChild(grid);
            anchor = viewport;
        }
        anchor.setPivot(Pivot.UpperLeft);
        anchor.style.position.set(Position.Absolute);
        anchor.style.left.set(InventoryShortcutLayout.LEFT_PERCENT, Unit.Percent);
        anchor.style.width.set(InventoryShortcutLayout.WIDTH_PERCENT, Unit.Percent);
        if (layout.above()) {
            anchor.style.bottom.set(InventoryShortcutLayout.FAR_EDGE_PERCENT, Unit.Percent);
            anchor.style.marginBottom.set(InventoryShortcutLayout.MARGIN, Unit.Pixel);
        } else {
            anchor.style.top.set(InventoryShortcutLayout.FAR_EDGE_PERCENT, Unit.Percent);
            anchor.style.marginTop.set(InventoryShortcutLayout.MARGIN, Unit.Pixel);
        }
        addChild(anchor);
    }

    private void attachMenu(Player player, OZUIElement container, int count, boolean showLabel, int scale) {
        boolean largeMenu = scale > 1;
        int singleRowCapacity = showLabel ? LABELS_PER_ROW : ICONS_PER_ROW;
        int largeMenuColumns = 3;
        if (largeMenu && player.getScreenResolutionX() > 0) {
            int cardWidth = (int) ((showLabel ? WIDTH_WITH_LABEL : 52) + 8) * scale;
            int usableWidth = (int) (player.getScreenResolutionX() * LARGE_MENU_WIDTH_PERCENT / 100f * 0.99f) - 8;
            // Flex wrapping uses the full available width. The height must use
            // the same column count or it creates empty scrollable rows.
            largeMenuColumns = Math.max(1, usableWidth / cardWidth);
        }
        int perRow = largeMenu ? largeMenuColumns : singleRowCapacity;
        int rowHeight = (showLabel ? 74 : 60) * scale;
        int rows = (count + perRow - 1) / perRow;
        int contentHeight = rows * rowHeight + 8;
        int screenHeight = player.getScreenResolutionY() > 0 ? player.getScreenResolutionY() : 720;
        boolean scrollMenu = largeMenu && contentHeight + 8 > screenHeight * 0.85f;
        container.setPivot(scrollMenu ? Pivot.UpperLeft : Pivot.MiddleCenter);
        if (scrollMenu) container.setPosition(0, 0, false);
        else container.setPosition(50, 50, true);
        // Leave room for padding and rounding inside the vertical scroll view.
        if (largeMenu) container.style.width.set(scrollMenu ? 99 : LARGE_MENU_WIDTH_PERCENT, Unit.Percent);
        else container.style.width.set(showLabel ? 1004 : 968, Unit.Pixel);
        container.style.height.set(contentHeight, Unit.Pixel);
        container.style.position.set(Position.Absolute);
        container.style.display.set(DisplayStyle.Flex);
        container.style.alignContent.set(Align.FlexStart);
        container.style.alignItems.set(Align.FlexStart);
        container.style.justifyContent.set(Justify.Center);
        container.style.flexDirection.set(FlexDirection.Row);
        container.style.flexWrap.set(Wrap.Wrap);
        container.style.paddingTop.set(4);
        container.style.paddingBottom.set(4);
        container.style.paddingLeft.set(4);
        container.style.paddingRight.set(4);
        container.setBackgroundColor(0, 0, 0, 0);

        if (scrollMenu) {
            UIScrollView viewport = new UIScrollView(UIScrollView.ScrollViewMode.Vertical);
            viewport.setPivot(Pivot.MiddleCenter);
            viewport.setPosition(50, 50, true);
            viewport.setSize(LARGE_MENU_WIDTH_PERCENT, 90, true);
            viewport.setHorizontalScrollerVisibility(UIScrollView.ScrollerVisibility.Hidden);
            viewport.setVerticalScrollerVisibility(UIScrollView.ScrollerVisibility.Auto);
            viewport.addChild(container);
            addChild(viewport);
        } else addChild(container);
    }

    private static String shortcutLabel(Player player, MenuItem item) {
        String label = item.getLabel();
        if (OZTools.name.equals(item.getPluginName())) {
            I18n texts = I18n.getInstance(OZTools.name);
            if (texts.get("tc.menu.privacyAdmin", player).equals(label)) {
                return texts.get("tc.menu.shortcut.approvals", player);
            }
        }
        return compactPluginLabel(label);
    }

    static String compactPluginLabel(String label) {
        if (label == null) return "";
        // Registered names include "OZ - Inventory Utils", "OZ Events" and "OZMail".
        return label.replaceFirst("^OZ(?:\\s+-\\s+|\\s+|(?=[A-Z][a-z]))(?=\\S)", "");
    }

    private static String shortcutTooltip(Player player, MenuItem item, boolean multipleActions) {
        String pluginName = item.getPluginName();
        String action = item.getLabel();
        if (!multipleActions || action == null || action.isBlank() || action.equals(pluginName)) {
            return pluginName;
        }
        return I18n.getInstance(OZTools.name).get("tc.menu.shortcut.action", player)
                .replace("PH_PLUGIN_NAME", pluginName)
                .replace("PH_ACTION", action);
    }

    private AdvancedButton buttonElement(Player player, MenuItem registration, boolean modal, int scale, boolean showLabel) {
        AdvancedButton button = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, UITheme.color("shortcut.border", 0xD7AE5577), UITheme.color("shortcut.background", 0x141414AA), UITheme.color("shortcut.text", 0xE8DDC6FF),
                UITheme.color("shortcut.hoverBorder", 0xF2C766BB), UITheme.color("shortcut.hoverBackground", 0x2A2419DD), "", event -> OZTools.dispatchPluginUiChange(() -> {
                    String attribute = modal ? MENU_ATTRIBUTE : PLAYER_ATTRIBUTE;
                    if (!player.isConnected() || player.getAttribute(attribute) != this) return;
                    if (!activated.compareAndSet(false, true)) return;
                    removePanel(player, attribute);
                    if (modal) {
                        player.closeAllActiveUIWindows();
                        OZTools.runAfterModalClose(player, () -> registration.getAction().onCall(player));
                    } else {
                        player.hideInventory();
                        registration.getAction().onCall(player);
                    }
                })));
        button.setPivot(Pivot.UpperLeft);
        button.style.position.set(Position.Relative);
        if (!modal) button.style.flexShrink.set(0);
        button.style.width.set((showLabel ? WIDTH_WITH_LABEL : InventoryShortcutLayout.BUTTON_SIZE) * scale, Unit.Pixel);
        button.style.height.set((InventoryShortcutLayout.BUTTON_SIZE + (showLabel ? InventoryShortcutLayout.LABEL_HEIGHT : 0)) * scale, Unit.Pixel);
        button.style.marginLeft.set(InventoryShortcutLayout.MARGIN * scale);
        button.style.marginRight.set(InventoryShortcutLayout.MARGIN * scale);
        button.style.marginTop.set(InventoryShortcutLayout.MARGIN * scale);
        button.style.marginBottom.set(InventoryShortcutLayout.MARGIN * scale);
        button.setHoverBorderWidth(1);
        button.setBorderEdgeRadius(4, false);

        // Resolve icon-key registrations for the current player. Calling the
        // keyless accessor here made all plugin shortcuts render without an
        // icon even though the radial menu resolved them correctly.
        TextureAsset icon = registration.getIcon(player);
        if (icon != null) {
            OZUIElement iconElement = new OZUIElement();
            iconElement.setPivot(showLabel ? Pivot.UpperCenter : Pivot.MiddleCenter);
            iconElement.style.position.set(Position.Absolute);
            iconElement.style.left.set(50, Unit.Percent);
            if (showLabel) {
                iconElement.style.top.set(4 * scale, Unit.Pixel);
            } else {
                iconElement.style.top.set(50, Unit.Percent);
            }
            iconElement.style.width.set(36 * scale, Unit.Pixel);
            iconElement.style.height.set(36 * scale, Unit.Pixel);
            iconElement.style.backgroundImage.set(icon);
            iconElement.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
            iconElement.setPickable(false);
            button.addChild(iconElement);
        }

        if (showLabel) {
            UILabel label = new UILabel(shortcutLabel(player, registration));
            label.setPivot(Pivot.UpperCenter);
            label.style.position.set(Position.Absolute);
            label.style.left.set(50, Unit.Percent);
            label.style.bottom.set(scale, Unit.Pixel);
            label.style.width.set((WIDTH_WITH_LABEL - 4) * scale, Unit.Pixel);
            label.style.height.set(14 * scale, Unit.Pixel);
            label.setFont(Font.Default);
            label.setFontSize(9 * scale);
            label.setFontColor(UITheme.color("shortcut.text", 0xE8DDC6FF));
            label.setTextAlign(TextAnchor.MiddleCenter);
            label.setTextWrap(false);
            label.setPickable(false);
            button.addChild(label);
        }

        return button;
    }
}
