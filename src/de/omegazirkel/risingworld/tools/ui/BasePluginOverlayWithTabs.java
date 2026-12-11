package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.style.Align;
import net.risingworld.api.ui.style.DisplayStyle;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Justify;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;
import net.risingworld.api.ui.style.Wrap;

public abstract class BasePluginOverlayWithTabs extends BasePluginOverlay {
    private static final float TAB_BAR_LEFT_PIXELS = 24f;
    private static final float TAB_BAR_TOP_PIXELS = 86f;
    private static final float TAB_BAR_HEIGHT_PIXELS = 38f;

    protected enum Tab {
        DEFAULT
    };

    protected Tab activeTab = null;
    protected OZUIElement tabContainer;
    private OZUIElement defaultTab;

    public BasePluginOverlayWithTabs(Player player, Callback<Player> onClose) {
        super(player, onClose);
    }

    @Override
    protected void rebuild() {
        super.rebuild();
        setupTabs();
    }

    protected void setupTabs() {
        setupTabContainer();
        if (activeTab == null) {
            activeTab = Tab.DEFAULT;
        }
        defaultTab = addTab(t().get("tc.ui.placeholder.tab.default", uiPlayer), 180, activeTab == Tab.DEFAULT, () -> {
            activeTab = Tab.DEFAULT;
            rebuild();
        });
    }

    protected void applyTabStyles() {
        styleTab(defaultTab, activeTab == Tab.DEFAULT);
    }

    protected void styleTab(OZUIElement tab, boolean active) {
        styleTab(tab, active, false);
    }

    protected void setupTabContainer() {
        tabContainer = new OZUIElement();
        tabContainer.setPivot(Pivot.UpperLeft);
        tabContainer.style.position.set(Position.Absolute);
        tabContainer.style.left.set(TAB_BAR_LEFT_PIXELS, Unit.Pixel);
        tabContainer.style.top.set(TAB_BAR_TOP_PIXELS, Unit.Pixel);
        tabContainer.style.right.set(TAB_BAR_LEFT_PIXELS, Unit.Pixel);
        tabContainer.style.height.set(TAB_BAR_HEIGHT_PIXELS, Unit.Pixel);
        tabContainer.style.display.set(DisplayStyle.Flex);
        tabContainer.style.alignContent.set(Align.FlexStart);
        tabContainer.style.alignItems.set(Align.FlexStart);
        tabContainer.style.justifyContent.set(Justify.FlexStart);
        tabContainer.style.flexDirection.set(FlexDirection.Row);
        tabContainer.style.flexWrap.set(Wrap.NoWrap);
        tabContainer.setBackgroundColor(0, 0, 0, 0);
        panel.addChild(tabContainer);
    }

    protected OZUIElement addTab(String text, float width, boolean active, Runnable action) {
        return addTab(text, width, active, false, action);
    }

    protected OZUIElement addTab(String text, float width, boolean active, boolean adminTab, Runnable action) {
        if (tabContainer == null) {
            setupTabContainer();
        }
        OZUIElement tab = tab(text, width, action);
        styleTab(tab, active, adminTab);
        tabContainer.addChild(tab);
        return tab;
    }

    protected OZUIElement tab(String text, float x, float y, float width, Runnable action) {
        OZUIElement tab = tab(text, width, action);
        tab.setPosition(x, y, false);
        return tab;
    }

    protected OZUIElement tab(String text, float width, Runnable action) {
        AdvancedButton tab = AdvancedButtonFactory.defaultButton("", event -> {
            if (action != null) {
                action.run();
            }
        });
        tab.setPivot(Pivot.UpperLeft);
        tab.setSize(width, 38, false);
        tab.setBorder(1);
        tab.setBorderEdgeRadius(4, false);

        UILabel label = new UILabel(text);
        label.setPivot(Pivot.MiddleCenter);
        label.setPosition(50, 50, true);
        label.setSize(100, 100, true);
        label.setFont(Font.DefaultBold);
        label.setFontSize(15);
        label.setTextAlign(TextAnchor.MiddleCenter);
        tab.addChild(label);
        return tab;
    }

    protected void styleTab(OZUIElement tab, boolean active, boolean adminTab) {
        if (tab == null) {
            return;
        }
        if (active && adminTab) {
            tab.setBackgroundColor(UITheme.color("tab.adminActiveBackground", 0x301A08EB));
            tab.setBorderColor(UITheme.color("tab.adminActiveBorder", 0xFF7A1FDB));
        } else if (active) {
            tab.setBackgroundColor(UITheme.color("tab.activeBackground", 0x141414D1));
            tab.setBorderColor(UITheme.color("tab.activeBorder", 0xF2BF40BD));
        } else if (adminTab) {
            tab.setBackgroundColor(UITheme.color("tab.adminBackground", 0x29120894));
            tab.setBorderColor(UITheme.color("tab.adminBorder", 0xFF7A1F6B));
        } else {
            tab.setBackgroundColor(UITheme.color("tab.background", 0x1A1A1A61));
            tab.setBorderColor(UITheme.color("tab.border", 0xF2BF403D));
        }
    }
}
