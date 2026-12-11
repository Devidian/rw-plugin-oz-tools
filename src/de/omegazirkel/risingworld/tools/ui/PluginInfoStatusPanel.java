package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

public class PluginInfoStatusPanel extends OverlayBackPanel {
    private static final String PLAYER_ATTRIBUTE = "tools.ui.pluginInfoStatusPanel";
    private static final float PANEL_SIZE_PIXELS = 560f;
    private static final float CONTENT_TOP_PIXELS = 122f;
    private static final float CONTENT_HEIGHT_PIXELS = 398f;

    @FunctionalInterface
    public interface ContentFactory {
        UIElement create(Player player);
    }

    private enum Tab {
        INFO,
        STATUS
    }

    private static I18n t() {
        return I18n.getInstance(OZTools.name);
    }

    private final String pluginName;
    private final ContentFactory infoFactory;
    private final ContentFactory statusFactory;
    private Tab activeTab = Tab.INFO;

    public static void show(Player player, String pluginName, String infoText, String statusText) {
        show(player, pluginName, textFactory(infoText), textFactory(statusText));
    }

    public static void show(Player player, String pluginName, ContentFactory infoFactory, ContentFactory statusFactory) {
        if (player == null) {
            return;
        }
        // Escape closes a native modal client-side, so this attribute can point
        // to an already removed element. Do not send a late removal command:
        // it can race and close the panel created below.
        player.deleteAttribute(PLAYER_ATTRIBUTE);
        PluginInfoStatusPanel panel = new PluginInfoStatusPanel(player, pluginName, infoFactory, statusFactory);
        player.addUIElement(panel, UITarget.Modal);
        player.setAttribute(PLAYER_ATTRIBUTE, panel);
    }

    public static void remove(Player player) {
        if (player == null) {
            return;
        }
        PluginInfoStatusPanel panel = (PluginInfoStatusPanel) player.getAttribute(PLAYER_ATTRIBUTE);
        if (panel != null) {
            player.removeUIElement(panel);
            player.deleteAttribute(PLAYER_ATTRIBUTE);
            player.closeAllActiveUIWindows();
        }
    }

    private static ContentFactory textFactory(String text) {
        return player -> textContent(text);
    }

    private static UIElement textContent(String text) {
        UILabel label = new UILabel(text == null ? "" : text);
        label.setRichTextEnabled(true);
        label.setPivot(Pivot.UpperLeft);
        label.style.position.set(Position.Absolute);
        label.style.left.set(0, Unit.Pixel);
        label.style.top.set(0, Unit.Pixel);
        label.style.width.set(100, Unit.Percent);
        label.style.minHeight.set(100, Unit.Percent);
        label.setFont(Font.Default);
        label.setFontSize(14);
        label.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        label.setTextAlign(TextAnchor.UpperLeft);
        label.setTextWrap(true);
        return label;
    }

    private PluginInfoStatusPanel(Player player, String pluginName, ContentFactory infoFactory,
            ContentFactory statusFactory) {
        super(player);
        this.pluginName = pluginName == null ? "" : pluginName;
        this.infoFactory = infoFactory == null ? textFactory("") : infoFactory;
        this.statusFactory = statusFactory == null ? textFactory("") : statusFactory;
        setClickable(false);
        rebuild();
    }

    private void rebuild() {
        removeAllChilds();

        OZUIElement panel = new OZUIElement();
        panel.setPivot(Pivot.MiddleCenter);
        panel.setPosition(50, 50, true);
        panel.style.width.set(PANEL_SIZE_PIXELS, Unit.Pixel);
        panel.style.height.set(PANEL_SIZE_PIXELS, Unit.Pixel);
        UITheme.applyBackground(panel, "panel.background", 0x000000DB);
        panel.setBorderColor(UITheme.color("panel.border", 0xF2BF4099));
        panel.setBorder(1);
        panel.setBorderEdgeRadius(6, false);
        addChild(panel);

        addHeader(panel);
        addTabs(panel);
        addContent(panel);
    }

    private void addHeader(OZUIElement panel) {
        UILabel title = new UILabel(t().get("tc.plugin.info.status.title", uiPlayer)
                .replace("PH_PLUGIN_NAME", pluginName));
        title.setPivot(Pivot.UpperLeft);
        title.style.position.set(Position.Absolute);
        title.style.left.set(24, Unit.Pixel);
        title.style.top.set(18, Unit.Pixel);
        title.style.right.set(72, Unit.Pixel);
        title.style.height.set(34, Unit.Pixel);
        title.setFont(Font.DefaultBold);
        title.setFontSize(24);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        title.setTextAlign(TextAnchor.MiddleLeft);
        title.setTextWrap(false);
        panel.addChild(title);

        AdvancedButton closeButton = AdvancedButtonFactory.defaultButton("X", event -> close());
        closeButton.setTextTooltip(t().get("tc.btn.close", uiPlayer));
        closeButton.setPivot(Pivot.UpperRight);
        closeButton.style.position.set(Position.Absolute);
        closeButton.style.right.set(10, Unit.Pixel);
        closeButton.style.top.set(18, Unit.Pixel);
        closeButton.setSize(34, 34, false);
        closeButton.setBorder(1);
        closeButton.setBorderColor(UITheme.color("close.border", 0xF2BF408A));
        closeButton.setHoverBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        closeButton.setBorderEdgeRadius(4, false);
        closeButton.setBackgroundColor(UITheme.color("close.background", 0x1F1A14E6));
        closeButton.setHoverBackgroundColor(UITheme.color("close.hover", 0x611F1AF2));
        UILabel closeLabel = new UILabel("X");
        closeLabel.setPivot(Pivot.MiddleCenter);
        closeLabel.setPosition(50, 50, true);
        closeLabel.setSize(100, 100, true);
        closeLabel.setFont(Font.DefaultBold);
        closeLabel.setFontSize(18);
        closeLabel.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        closeLabel.setTextAlign(TextAnchor.MiddleCenter);
        closeButton.addChild(closeLabel);
        panel.addChild(closeButton);
    }

    private void addTabs(OZUIElement panel) {
        panel.addChild(tab(t().get("tc.plugin.info.status.tab.info", uiPlayer), 24, Tab.INFO));
        panel.addChild(tab(t().get("tc.plugin.info.status.tab.status", uiPlayer), 170, Tab.STATUS));
    }

    private OZUIElement tab(String label, float x, Tab tab) {
        boolean active = activeTab == tab;
        AdvancedButton tabButton = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, active ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("separator.secondary", 0x5E4A25FF),
                active ? UITheme.color("navigation.activeBackground", 0x3A2D18D8) : UITheme.color("navigation.background", 0x181713C8), active ? UITheme.color("text.accent", 0xF2C766FF) : UITheme.color("text.primary", 0xF4F0E6FF),
                UITheme.color("navigation.activeBorder", 0xD7AE55FF), UITheme.color("navigation.hover", 0x2A2419E8), "", event -> {
                    activeTab = tab;
                    rebuild();
                }));
        tabButton.setPivot(Pivot.UpperLeft);
        tabButton.style.position.set(Position.Absolute);
        tabButton.style.left.set(x, Unit.Pixel);
        tabButton.style.top.set(76, Unit.Pixel);
        tabButton.setSize(134, 36, false);
        tabButton.setBackgroundColor(active ? UITheme.color("navigation.activeBackground", 0x3A2D18D8) : UITheme.color("navigation.background", 0x181713C8));
        tabButton.setHoverBackgroundColor(UITheme.color("navigation.hover", 0x2A2419E8));
        tabButton.setBorder(1);
        tabButton.setBorderColor(active ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("separator.secondary", 0x5E4A25FF));
        tabButton.setHoverBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        tabButton.setBorderEdgeRadius(4, false);

        UILabel tabLabel = new UILabel(label);
        tabLabel.setPivot(Pivot.MiddleCenter);
        tabLabel.setPosition(50, 50, true);
        tabLabel.setSize(100, 100, true);
        tabLabel.setFont(Font.DefaultBold);
        tabLabel.setFontSize(14);
        tabLabel.setFontColor(active ? UITheme.color("text.accent", 0xF2C766FF) : UITheme.color("text.primary", 0xF4F0E6FF));
        tabLabel.setTextAlign(TextAnchor.MiddleCenter);
        tabButton.addChild(tabLabel);
        return tabButton;
    }

    private void addContent(OZUIElement panel) {
        UIScrollView scrollView = new UIScrollView(ScrollViewMode.Vertical);
        scrollView.setPivot(Pivot.UpperLeft);
        scrollView.style.position.set(Position.Absolute);
        scrollView.style.left.set(24, Unit.Pixel);
        scrollView.style.top.set(CONTENT_TOP_PIXELS, Unit.Pixel);
        scrollView.style.width.set(PANEL_SIZE_PIXELS - 48, Unit.Pixel);
        scrollView.style.height.set(CONTENT_HEIGHT_PIXELS, Unit.Pixel);
        scrollView.style.paddingTop.set(14);
        scrollView.style.paddingBottom.set(14);
        scrollView.style.paddingLeft.set(14);
        scrollView.style.paddingRight.set(14);
        UITheme.applyBackground(scrollView, "container.background", 0x1414148C);
        scrollView.setBorder(1);
        scrollView.setBorderColor(UITheme.color("container.border", 0xF2BF407A));
        scrollView.setBorderEdgeRadius(4, false);

        UIElement content = activeTab == Tab.INFO ? infoFactory.create(uiPlayer) : statusFactory.create(uiPlayer);
        if (content != null) {
            scrollView.addChild(content);
        }
        panel.addChild(scrollView);
    }

    private void close() {
        remove(uiPlayer);
    }
}
