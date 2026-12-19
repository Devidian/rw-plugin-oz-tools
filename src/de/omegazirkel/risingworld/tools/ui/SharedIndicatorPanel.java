package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import java.util.List;

import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.style.Align;
import net.risingworld.api.ui.style.DisplayStyle;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Justify;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.Unit;
import net.risingworld.api.ui.style.Wrap;

public class SharedIndicatorPanel extends OZUIElement {
    private static final String PLAYER_ATTRIBUTE = "tools.ui.sharedIndicatorPanel";

    private static final String ZONE_FALLBACK = "tools.ui.zoneIndicatorFallback";

    public static void refresh(Player player) {
        if (player == null || !player.isConnected() || !player.isSpawned()) {
            remove(player);
            return;
        }
        // The shortcut panel is optional even while the native inventory is open.
        if (ItemInspectorPanel.isInventoryOpen(player) || InventoryOverlayPanel.isVisible(player)) {
            remove(player);
            return;
        }
        removePanel(player, PLAYER_ATTRIBUTE);
        List<SharedIndicator> indicators = SharedIndicators.visibleIndicators(player);
        Object column = player.getAttribute("tools.ui.zoneIndicatorColumn");
        boolean vertical = column instanceof UIElement;
        List<SharedIndicator> zones = indicators.stream().filter(SharedIndicatorPanel::isZone).toList();
        if ((vertical ? column : player.getAttribute("tools.ui.zoneIndicatorHost")) instanceof UIElement host) {
            removePanel(player, ZONE_FALLBACK);
            updateZoneRow(player, host, zones, vertical);
        } else if (zones.isEmpty()) {
            removePanel(player, ZONE_FALLBACK);
        } else if (player.getAttribute(ZONE_FALLBACK) instanceof UIElement fallback) {
            updateZoneRow(player, fallback, zones, true);
        } else {
            // Match the lower-left Land Claim column even before its HUD has attached.
            UIElement fallback = new UIElement();
            fallback.style.position.set(Position.Absolute);
            fallback.style.left.set(6, Unit.Pixel);
            fallback.style.bottom.set(130, Unit.Pixel);
            fallback.setSize(24, 85, false);
            fallback.setPickable(false);
            updateZoneRow(player, fallback, zones, true);
            player.addUIElement(fallback, UITarget.HUD);
            player.setAttribute(ZONE_FALLBACK, fallback);
        }
        indicators = notifications(indicators);
        if (indicators.isEmpty()) {
            return;
        }

        SharedIndicatorPanel panel = new SharedIndicatorPanel(player, indicators);
        player.addUIElement(panel, UITarget.HUD);
        player.setAttribute(PLAYER_ATTRIBUTE, panel);
    }

    public static void remove(Player player) {
        if (player == null) {
            return;
        }
        removePanel(player, PLAYER_ATTRIBUTE);
        removePanel(player, ZONE_FALLBACK);
    }

    private static void removePanel(Player player, String attribute) {
        // UIElement remains compatible across plugin class loader changes.
        if (player.getAttribute(attribute) instanceof UIElement panel) {
            player.deleteAttribute(attribute);
            if (player.isConnected()) player.removeUIElement(panel);
        }
    }

    static List<SharedIndicator> notifications(List<SharedIndicator> indicators) {
        return indicators.stream().filter(icon -> !isZone(icon)).toList();
    }

    private SharedIndicatorPanel(Player player, List<SharedIndicator> indicators) {
        setPivot(Pivot.MiddleCenter);
        style.position.set(Position.Absolute);
        style.left.set(50, Unit.Percent);
        style.top.set(50, Unit.Pixel);
        style.width.set(70, Unit.Percent);
        style.height.set(38, Unit.Pixel);
        setBackgroundColor(0, 0, 0, 0);
        setClickable(false);

        OZUIElement container = new OZUIElement();
        container.setPivot(Pivot.UpperLeft);
        container.style.position.set(Position.Absolute);
        container.style.left.set(22, Unit.Pixel);
        container.style.top.set(28, Unit.Pixel);
        container.style.width.set(indicators.size() * 30 + 10, Unit.Pixel);
        container.style.height.set(34, Unit.Pixel);
        container.style.display.set(DisplayStyle.Flex);
        container.style.alignContent.set(Align.Center);
        container.style.alignItems.set(Align.Center);
        container.style.justifyContent.set(Justify.FlexStart);
        container.style.flexDirection.set(FlexDirection.Row);
        container.style.flexWrap.set(Wrap.NoWrap);
        container.style.paddingLeft.set(4);
        container.style.paddingRight.set(4);
        container.style.paddingTop.set(4);
        container.style.paddingBottom.set(4);
        container.setBackgroundColor(0x00000000);
        container.setBorderEdgeRadius(4, false);

        for (SharedIndicator indicator : indicators) {
            OZUIElement element = indicatorElement(player, indicator);
            if (element != null) {
                container.addChild(element);
            }
        }

        addChild(container);
    }

    static boolean isZone(SharedIndicator indicator) {
        String key = indicator.getIconKey();
        return key.startsWith("zone-") && key.endsWith("-indicator");
    }

    private static void updateZoneRow(Player player, UIElement host, List<SharedIndicator> zones, boolean vertical) {
        if (zones.isEmpty()) {
            if (host.getChildCount() > 0) host.removeAllChilds();
            return;
        }
        List<String> keys = zones.stream().map(SharedIndicator::getIconKey).toList();
        if (host.getChildCount() == 1 && host.getChilds().getFirst() instanceof ZoneRow row
                && row.keys.equals(keys) && row.getChildCount() == keys.size()) return;
        host.removeAllChilds();
        ZoneRow row = new ZoneRow(keys, vertical);
        for (SharedIndicator zone : zones) {
            OZUIElement icon = indicatorElement(player, zone);
            if (icon != null) {
                if (vertical || row.getChildCount() == 0) icon.style.marginLeft.set(0);
                if (vertical) icon.style.marginRight.set(0);
                icon.setBackgroundColor(0x00000000);
                row.addChild(icon);
            }
        }
        if (row.getChildCount() > 0) host.addChild(row);
    }

    private static final class ZoneRow extends UIElement {
        private final List<String> keys;

        ZoneRow(List<String> keys, boolean vertical) {
            this.keys = keys;
            style.position.set(Position.Relative);
            style.flexDirection.set(vertical ? FlexDirection.Column : FlexDirection.Row);
            if (!vertical) style.height.set(24, Unit.Pixel);
        }
    }

    private static OZUIElement indicatorElement(Player player, SharedIndicator indicator) {
        TextureAsset icon = AssetManager.getIcon(player, indicator.getIconKey());
        if (icon == null) {
            return null;
        }

        OZUIElement element = new OZUIElement();
        element.setPivot(Pivot.UpperLeft);
        element.style.width.set(24, Unit.Pixel);
        element.style.height.set(24, Unit.Pixel);
        element.style.marginLeft.set(3);
        element.style.marginRight.set(3);
        element.setPadding(5);
        element.setBorderEdgeRadius(4, false);
        element.style.backgroundImage.set(icon);
        element.style.backgroundImageScaleMode.set(ScaleMode.ScaleToFit);
        element.setBackgroundColor(UITheme.color("indicator.background", 0x00000044));
        element.setClickable(false);
        return element;
    }
}
