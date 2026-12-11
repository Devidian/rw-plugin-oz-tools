package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import net.risingworld.api.callbacks.Callback;
import net.risingworld.api.events.player.ui.PlayerUIElementClickEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;
import net.risingworld.api.ui.style.Align;
import net.risingworld.api.ui.style.DisplayStyle;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Justify;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;
import net.risingworld.api.ui.style.Wrap;

public abstract class BasePlayerPluginSettingsPanel extends OZUIElement {

    private static I18n t() {
        return I18n.getInstance(OZTools.name);
    }

    private String title;
    private Player uiPlayer;
    protected UIScrollView settingsContainer;
    protected OZUIElement flexWrapper;

    public BasePlayerPluginSettingsPanel(Player uiPlayer, String title) {
        this.uiPlayer = uiPlayer;
        this.title = title;
        setPivot(Pivot.UpperLeft);
        setSize(100, 100, true);
    }

    public void updateUI() {
        // clear all childs
        this.removeAllChilds();

        // add title label
        UILabel titleLabel = new UILabel(headingText());
        titleLabel.setPivot(Pivot.UpperLeft);
        titleLabel.style.left.set(5, Unit.Percent);
        titleLabel.style.top.set(0, Unit.Pixel);
        titleLabel.style.width.set(90, Unit.Percent);
        titleLabel.style.height.set(32, Unit.Pixel);
        titleLabel.setFont(Font.DefaultBold);
        titleLabel.setFontSize(22);
        titleLabel.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        titleLabel.setTextAlign(TextAnchor.MiddleLeft);
        this.addChild(titleLabel);
        // add description label
        UILabel descLabel = new UILabel(descriptionText());
        descLabel.setPivot(Pivot.UpperLeft);
        descLabel.style.left.set(5, Unit.Percent);
        descLabel.style.top.set(12, Unit.Pixel);
        descLabel.style.width.set(90, Unit.Percent);
        descLabel.style.height.set(24, Unit.Pixel);
        descLabel.setFont(Font.Default);
        descLabel.setFontSize(14);
        descLabel.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        descLabel.setTextAlign(TextAnchor.MiddleLeft);
        this.addChild(descLabel);
        // add content
        UIScrollView content = createSettingsContent();
        content.setPivot(Pivot.UpperLeft);
        content.style.left.set(4, Unit.Percent);
        content.style.top.set(48, Unit.Pixel);
        content.setSize(92, 68, true);
        content.style.borderTopWidth.set(1);
        content.style.borderTopColor.set(UITheme.color("separator.primary", 0x6A5228FF));
        this.addChild(content);

    }

    protected String headingText() {
        return t().get("tc.settings.title", uiPlayer).replace("PH_PLUGIN_NAME", title);
    }

    protected String descriptionText() {
        return t().get("tc.settings.desc", uiPlayer).replace("PH_PLUGIN_NAME", title);
    }

    protected UIElement createIconStyleSettings() {
        OZUIElement bar = defaultSettingsContainer();
        bar.addChild(defaultSettingsLabel(t().get("tc.tools.setting.icon.style.global", uiPlayer)));

        UIElement buttons = switchButtons(
                uiPlayer,
                ToolsPlayerPreferences.classicIconStyle(uiPlayer),
                event -> {
                    String next = ToolsPlayerPreferences.classicIconStyle(uiPlayer)
                            ? ToolsPlayerPreferences.ICON_STYLE_MODERN
                            : ToolsPlayerPreferences.ICON_STYLE_CLASSIC;
                    ToolsPlayerPreferences.setIconStyle(uiPlayer, next);
                    redrawContent();
                },
                t().get("tc.tools.icon.style.modern", uiPlayer),
                t().get("tc.tools.icon.style.classic", uiPlayer));
        buttons.setPivot(Pivot.LowerLeft);
        buttons.setPosition(0, 100, true);
        buttons.style.width.set(100, Unit.Percent);
        buttons.style.height.set(38, Unit.Pixel);
        bar.addChild(buttons);
        return bar;
    }

    protected OZUIElement defaultSettingsContainer() {
        OZUIElement element = new OZUIElement();
        element.setPivot(Pivot.UpperLeft);
        element.style.width.set(270, Unit.Pixel);
        element.style.minWidth.set(240, Unit.Pixel);
        element.style.height.set(96, Unit.Pixel);
        element.style.display.set(DisplayStyle.Flex);
        element.setBackgroundColor(UITheme.color("row.background", 0x181713D8));
        element.setMargin(8);
        element.setPadding(10);
        element.setBorder(1);
        element.setBorderColor(UITheme.color("row.border", 0x7A5D2AFF));
        return element;
    }

    protected UILabel defaultSettingsLabel(String labelText) {
        UILabel label = new UILabel(labelText);
        label.setPivot(Pivot.UpperLeft);
        label.setPosition(10, 8, false);
        label.style.width.set(92, Unit.Percent);
        label.style.height.set(62, Unit.Pixel);
        label.setFontSize(13);
        label.setFont(Font.DefaultBold);
        label.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        label.setTextAlign(TextAnchor.UpperLeft);
        label.setTextWrap(true);
        return label;
    }

    protected UIElement switchButtons(Player uiPlayer, Boolean isEnabled,
            Callback<PlayerUIElementClickEvent> onSwitch) {
        return switchButtons(uiPlayer, isEnabled, onSwitch, t().get("tc.ui.btn.off", uiPlayer),
                t().get("tc.ui.btn.on", uiPlayer));
    }

    protected UIElement switchButtons(Player uiPlayer, Boolean isEnabled,
            Callback<PlayerUIElementClickEvent> onSwitch, String labelA, String labelB) {

        // toggle button container
        UIElement buttonContainer = new UIElement();
        buttonContainer.setPivot(Pivot.LowerLeft);
        buttonContainer.setPosition(0, 100, true);
        buttonContainer.style.width.set(100, Unit.Percent);
        buttonContainer.style.height.set(38, Unit.Pixel);
        buttonContainer.style.paddingLeft.set(10);
        buttonContainer.style.paddingRight.set(10);
        buttonContainer.style.paddingTop.set(4);
        buttonContainer.style.paddingBottom.set(6);
        buttonContainer.style.borderTopColor.set(UITheme.color("separator.secondary", 0x5E4A25FF));
        buttonContainer.style.borderTopWidth.set(1);
        buttonContainer.style.display.set(DisplayStyle.Flex);
        buttonContainer.style.flexDirection.set(FlexDirection.Row);
        buttonContainer.style.alignContent.set(Align.Center);
        buttonContainer.style.justifyContent.set(Justify.Center);
        // buttons
        AdvancedButton buttonA = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, UITheme.color("row.border", 0x7A5D2AFF),
                isEnabled ? UITheme.color("switch.negativeInactive", 0x2C1717FF) : UITheme.color("switch.negativeActive", 0x5A2424FF), isEnabled ? UITheme.color("text.secondary", 0xD8D0C0FF) : UITheme.color("text.accent", 0xF2C766FF),
                UITheme.color("text.warning", 0xD7AE55FF), isEnabled ? UITheme.color("switch.negativeInactiveHover", 0x482020FF) : UITheme.color("switch.negativeActiveHover", 0x743030FF), labelA, onSwitch));
        AdvancedButton buttonB = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, UITheme.color("row.border", 0x7A5D2AFF),
                isEnabled ? UITheme.color("switch.positiveActive", 0x1D4D2AFF) : UITheme.color("switch.positiveInactive", 0x182F20FF), isEnabled ? UITheme.color("text.accent", 0xF2C766FF) : UITheme.color("text.secondary", 0xD8D0C0FF),
                UITheme.color("text.warning", 0xD7AE55FF), isEnabled ? UITheme.color("switch.positiveActiveHover", 0x286B39FF) : UITheme.color("switch.positiveInactiveHover", 0x244D30FF), labelB, onSwitch));
        buttonA.setPivot(Pivot.UpperLeft);
        buttonB.setPivot(Pivot.UpperLeft);
        buttonA.setSize(82, 28, false);
        buttonB.setSize(82, 28, false);
        buttonA.setMargin(2);
        buttonB.setMargin(2);
        buttonContainer.addChild(buttonA);
        buttonContainer.addChild(buttonB);

        return buttonContainer;
    }

    protected UIScrollView createSettingsContent() {
        settingsContainer = new UIScrollView(ScrollViewMode.Vertical);
        settingsContainer.setSize(100, 100, true);
        settingsContainer.style.paddingBottom.set(12);
        settingsContainer.style.paddingTop.set(12);
        settingsContainer.style.paddingLeft.set(12);
        settingsContainer.style.paddingRight.set(12);
        flexWrapper = new OZUIElement();
        flexWrapper.style.width.set(100, Unit.Percent);
        flexWrapper.style.height.set(100, Unit.Percent);
        flexWrapper.style.display.set(DisplayStyle.Flex);
        flexWrapper.style.alignContent.set(Align.FlexStart);
        flexWrapper.style.justifyContent.set(Justify.FlexStart);
        flexWrapper.style.flexDirection.set(FlexDirection.Row);
        flexWrapper.style.flexWrap.set(Wrap.Wrap);
        settingsContainer.addChild(flexWrapper);
        redrawContent();

        return settingsContainer;
    }

    protected abstract void redrawContent();
}
