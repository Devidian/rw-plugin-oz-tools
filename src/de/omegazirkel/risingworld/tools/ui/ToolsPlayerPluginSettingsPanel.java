package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import java.util.List;
import java.util.function.IntConsumer;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UITextField;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Unit;

public class ToolsPlayerPluginSettingsPanel extends BasePlayerPluginSettingsPanel {
    private static final List<Integer> PAGE_SIZES = List.of(5, 10, 15);
    private static final List<String> LANGUAGE_SOURCES = List.of(ToolsPlayerPreferences.LANGUAGE_SOURCE_SYSTEM,
            ToolsPlayerPreferences.LANGUAGE_SOURCE_GAME, ToolsPlayerPreferences.LANGUAGE_SOURCE_CUSTOM);
    private final Player uiPlayer;

    private static I18n t() {
        return I18n.getInstance(OZTools.name);
    }

    public ToolsPlayerPluginSettingsPanel(Player uiPlayer, String pluginLabel) {
        super(uiPlayer, pluginLabel);
        this.uiPlayer = uiPlayer;
    }

    @Override
    protected void redrawContent() {
        flexWrapper.removeAllChilds();
        flexWrapper.addChild(createIconStyleSettings());
        flexWrapper.addChild(createChoiceSettings(
                "tc.tools.setting.quick.menu.scale", List.of("x1", "x2", "x3"),
                ToolsPlayerPreferences.quickMenuScale(uiPlayer) - 1, index -> {
                    ToolsPlayerPreferences.setQuickMenuScale(uiPlayer, index + 1);
                    redrawContent();
                }));
        OZUIElement labels = defaultSettingsContainer();
        labels.addChild(defaultSettingsLabel(t().get("tc.tools.setting.inventory.labels", uiPlayer)));
        labels.addChild(switchButtons(uiPlayer, ToolsPlayerPreferences.showInventoryShortcutLabels(uiPlayer), event -> {
            boolean next = !ToolsPlayerPreferences.showInventoryShortcutLabels(uiPlayer);
            ToolsPlayerPreferences.setShowInventoryShortcutLabels(uiPlayer, next);
            InventoryOverlayPanel.refreshAllVisible();
            redrawContent();
        }));
        flexWrapper.addChild(labels);
        OZUIElement shortcuts = defaultSettingsContainer();
        shortcuts.addChild(defaultSettingsLabel(t().get("tc.tools.setting.inventory.shortcuts", uiPlayer)));
        shortcuts.addChild(switchButtons(uiPlayer, ToolsPlayerPreferences.showInventoryShortcuts(uiPlayer), event -> {
            boolean next = !ToolsPlayerPreferences.showInventoryShortcuts(uiPlayer);
            ToolsPlayerPreferences.setShowInventoryShortcuts(uiPlayer, next);
            InventoryOverlayPanel.refreshAllVisible();
            redrawContent();
        }));
        flexWrapper.addChild(shortcuts);
        OZUIElement position = defaultSettingsContainer();
        position.addChild(defaultSettingsLabel(t().get("tc.tools.setting.inventory.above", uiPlayer)));
        boolean alwaysAbove = ToolsPlayerPreferences.alwaysAboveInventory(uiPlayer);
        position.addChild(switchButtons(uiPlayer, alwaysAbove, event -> {
            ToolsPlayerPreferences.setAlwaysAboveInventory(uiPlayer, !alwaysAbove);
            InventoryOverlayPanel.refreshAllVisible();
            redrawContent();
        }, t().get("tc.tools.setting.inventory.auto", uiPlayer), t().get("tc.tools.setting.inventory.always", uiPlayer)));
        flexWrapper.addChild(position);
        flexWrapper.addChild(createPluginPageSizeSettings());
        if (uiPlayer.isAdmin()) {
            OZUIElement inspector = defaultSettingsContainer();
            inspector.addChild(defaultSettingsLabel(t().get("tc.tools.setting.inspector", uiPlayer)));
            inspector.addChild(switchButtons(uiPlayer, ToolsPlayerPreferences.showItemInspector(uiPlayer), event -> {
                if (!uiPlayer.isAdmin()) return;
                ToolsPlayerPreferences.setShowItemInspector(uiPlayer, !ToolsPlayerPreferences.showItemInspector(uiPlayer));
                ItemInspectorPanel.refreshPreference(uiPlayer);
                redrawContent();
            }));
            flexWrapper.addChild(inspector);
        }
        flexWrapper.addChild(createLanguageSettings());
    }

    private OZUIElement createChoiceSettings(String title, List<String> labels, int selected, IntConsumer onSelect) {
        OZUIElement container = defaultSettingsContainer();
        container.addChild(defaultSettingsLabel(t().get(title, uiPlayer)));
        for (int index = 0; index < labels.size(); index++) {
            int option = index;
            boolean active = option == selected;
            AdvancedButton button = AdvancedButtonFactory.custom(new AdvancedButtonState(
                    AdvancedBaseButton.State.DEFAULT,
                    active ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("row.border", 0x7A5D2AFF),
                    active ? UITheme.color("switch.positiveActive", 0x1D4D2AFF) : UITheme.color("switch.positiveInactive", 0x182F20FF),
                    active ? UITheme.color("text.accent", 0xF2C766FF) : UITheme.color("text.secondary", 0xD8D0C0FF),
                    UITheme.color("navigation.activeBorder", 0xD7AE55FF),
                    active ? UITheme.color("switch.positiveActiveHover", 0x286B39FF) : UITheme.color("switch.positiveInactiveHover", 0x244D30FF),
                    labels.get(index), event -> {
                        if (!active) onSelect.accept(option);
                    }));
            button.setPivot(Pivot.UpperLeft);
            button.setPosition(10 + option * 78, 56, false);
            button.setSize(72, 28, false);
            container.addChild(button);
        }
        return container;
    }

    private OZUIElement createPluginPageSizeSettings() {
        return createChoiceSettings("tc.tools.setting.plugin.page.size",
                PAGE_SIZES.stream().map(String::valueOf).toList(),
                PAGE_SIZES.indexOf(ToolsPlayerPreferences.pluginPageSize(uiPlayer)), index -> {
                    ToolsPlayerPreferences.setPluginPageSize(uiPlayer, PAGE_SIZES.get(index));
                    refreshOverlay();
                });
    }

    private OZUIElement createLanguageSettings() {
        String selected = ToolsPlayerPreferences.languageSource(uiPlayer);
        OZUIElement container = createChoiceSettings("tc.tools.setting.language",
                LANGUAGE_SOURCES.stream().map(source -> t().get("tc.tools.language." + source, uiPlayer)).toList(),
                LANGUAGE_SOURCES.indexOf(selected), index -> {
                    ToolsPlayerPreferences.setLanguageSource(uiPlayer, LANGUAGE_SOURCES.get(index));
                    refreshOverlay();
                });
        if (ToolsPlayerPreferences.LANGUAGE_SOURCE_CUSTOM.equals(selected)) {
            container.style.height.set(130, Unit.Pixel);
            UITextField language = new CustomLanguageField(uiPlayer);
            language.setPivot(Pivot.UpperLeft);
            language.setPosition(10, 90, false);
            language.style.width.set(92, Unit.Percent);
            language.style.height.set(30, Unit.Pixel);
            language.setFontSize(13);
            language.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
            language.setMaxCharacters(8);
            language.setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
            language.setBorder(1);
            language.setBorderColor(UITheme.color("separator.secondary", 0x5E4A25FF));
            container.addChild(language);
        }
        return container;
    }

    private void refreshOverlay() {
        if (uiPlayer.getAttribute("tools.ui.overlay") instanceof PlayerPluginSettingsOverlay overlay) {
            overlay.updateUI();
        } else {
            redrawContent();
        }
    }

    public static void handleTextFieldChange(PlayerUITextFieldChangeEvent event) {
        if (event == null || !(event.getUITextField() instanceof CustomLanguageField field)) return;
        Player player = event.getPlayer();
        if (player != null && player.getDbID() == field.ownerId
                && ToolsPlayerPreferences.LANGUAGE_SOURCE_CUSTOM.equals(ToolsPlayerPreferences.languageSource(player))) {
            ToolsPlayerPreferences.setCustomLanguage(player, event.getNewText());
        }
    }

    private static final class CustomLanguageField extends UITextField {
        private final int ownerId;

        private CustomLanguageField(Player player) {
            super(ToolsPlayerPreferences.customLanguage(player));
            ownerId = player.getDbID();
        }
    }
}
