package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import java.util.HashSet;
import de.omegazirkel.risingworld.tools.bridge.MapLayerSettings;
import java.util.List;
import java.util.Set;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsEntry;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsType;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UITextField;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;
import net.risingworld.api.ui.style.Align;
import net.risingworld.api.ui.style.DisplayStyle;
import net.risingworld.api.ui.style.FlexDirection;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Justify;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.StyleKeyword;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

public class AdminPluginSettingsPanel extends OZUIElement {
    static final int TEXT_LIMIT = 16384;
    private static final Set<Integer> INTEGER_INPUT_IDS = new HashSet<>();

    private final Player uiPlayer;
    private final PlayerPluginAdminSettings adminSettings;
    private final Runnable refreshOverlay;

    private UIScrollView settingsContainer;
    private OZUIElement flexWrapper;

    private static I18n t() {
        return I18n.getInstance(OZTools.name);
    }

    private I18n pluginI18n() {
        return I18n.getInstance(adminSettings.pluginLabel);
    }

    public AdminPluginSettingsPanel(
            Player uiPlayer,
            PlayerPluginAdminSettings adminSettings,
            Runnable refreshOverlay) {
        this.uiPlayer = uiPlayer;
        this.adminSettings = adminSettings;
        this.refreshOverlay = refreshOverlay;
        setPivot(Pivot.UpperLeft);
        setSize(100, 100, true);
    }

    public void updateUI() {
        removeAllChilds();

        UILabel titleLabel = new UILabel(
                t().get("tc.plugin.settings.title", uiPlayer).replace("PH_PLUGIN_NAME", adminSettings.pluginLabel));
        titleLabel.setPivot(Pivot.UpperLeft);
        titleLabel.style.left.set(5, Unit.Percent);
        titleLabel.style.top.set(0, Unit.Pixel);
        titleLabel.style.width.set(66, Unit.Percent);
        titleLabel.style.height.set(32, Unit.Pixel);
        titleLabel.setFont(Font.DefaultBold);
        titleLabel.setFontSize(22);
        titleLabel.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        titleLabel.setTextAlign(TextAnchor.MiddleLeft);
        addChild(titleLabel);

        if (adminSettings.canReload()) {
            OZUIElement reloadButton = actionButton(t().get("tc.plugin.settings.reload", uiPlayer));
            reloadButton.setPivot(Pivot.UpperLeft);
            reloadButton.style.position.set(Position.Absolute);
            reloadButton.style.right.set(5, Unit.Percent);
            reloadButton.style.top.set(0, Unit.Pixel);
            reloadButton.setClickAction(event -> {
                adminSettings.reload();
                refreshOverlay.run();
            });
            addChild(reloadButton);
        }

        UILabel descLabel = new UILabel(t().get("tc.plugin.settings.desc", uiPlayer));
        descLabel.setPivot(Pivot.UpperLeft);
        descLabel.style.left.set(5, Unit.Percent);
        descLabel.style.top.set(12, Unit.Pixel);
        descLabel.style.width.set(90, Unit.Percent);
        descLabel.style.height.set(24, Unit.Pixel);
        descLabel.setFont(Font.Default);
        descLabel.setFontSize(14);
        descLabel.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        descLabel.setTextAlign(TextAnchor.MiddleLeft);
        addChild(descLabel);

        UIScrollView content = createDataContent();
        content.setPivot(Pivot.UpperLeft);
        content.style.left.set(4, Unit.Percent);
        content.style.top.set(90, Unit.Pixel);
        content.setSize(92, 78, true);
        content.style.borderTopWidth.set(1);
        content.style.borderTopColor.set(UITheme.color("separator.primary", 0x6A5228FF));
        addChild(content);
    }

    protected UIScrollView createDataContent() {
        settingsContainer = new UIScrollView(ScrollViewMode.Vertical);
        settingsContainer.style.position.set(Position.Absolute);
        settingsContainer.setSize(100, 100, true);
        settingsContainer.style.paddingBottom.set(12);
        settingsContainer.style.paddingTop.set(12);
        settingsContainer.style.paddingLeft.set(12);
        settingsContainer.style.paddingRight.set(12);
        flexWrapper = new OZUIElement();
        flexWrapper.setPosition(0, 0, false);
        flexWrapper.style.width.set(100, Unit.Percent);
        flexWrapper.style.position.set(Position.Relative);
        flexWrapper.style.height.set(StyleKeyword.Auto);
        flexWrapper.style.flexShrink.set(0);
        flexWrapper.style.display.set(DisplayStyle.Flex);
        flexWrapper.style.alignContent.set(Align.FlexStart);
        flexWrapper.style.justifyContent.set(Justify.FlexStart);
        flexWrapper.style.flexDirection.set(FlexDirection.Column);
        settingsContainer.addChild(flexWrapper);
        redrawRows();

        return settingsContainer;
    }

    private void redrawRows() {
        flexWrapper.removeAllChilds();
        List<AdminSettingsEntry> entries = adminSettings.getProvider().entries();
        List<AdminSettingsEntry> layers = MapLayerSettings.entries(adminSettings.pluginLabel, uiPlayer,
                t().get("tc.mapLayers.title", uiPlayer), t().get("tc.mapLayers.description", uiPlayer));
        if (entries == null) entries = List.of();
        if (entries.isEmpty() && layers.isEmpty()) {
            flexWrapper.addChild(messageLabel(t().get("tc.plugin.settings.empty", uiPlayer)));
            return;
        }
        for (AdminSettingsEntry entry : java.util.stream.Stream.concat(entries.stream(), layers.stream()).toList()) {
            flexWrapper.addChild(entry.isGroup() ? groupRow(entry) : row(entry));
        }
    }

    private OZUIElement groupRow(AdminSettingsEntry entry) {
        OZUIElement row = wrappingRow(48);
        row.style.marginTop.set(8);
        row.setBackgroundColor(UITheme.color("settings.groupBackground", 0x0F0E0ACC));
        row.style.borderBottomWidth.set(1);
        row.style.borderBottomColor.set(UITheme.color("settings.groupBorder", 0xD7AE55AA));
        row.addChild(settingLabel(settingText(entry, "LABEL", entry.getLabel()), 92, 15, true, UITheme.color("text.accent", 0xF2C766FF)));
        String description = settingText(entry, "DESC", entry.getDescription());
        if (!description.isBlank()) {
            row.addChild(settingLabel(description, 92, 12, false, UITheme.color("text.muted", 0xC8C0B2FF)));
        }
        return row;
    }

    private OZUIElement wrappingRow(int minimumHeight) {
        OZUIElement row = new OZUIElement();
        row.setPivot(Pivot.UpperLeft);
        row.style.position.set(Position.Relative);
        row.style.width.set(100, Unit.Percent);
        row.style.height.set(StyleKeyword.Auto);
        row.style.minHeight.set(minimumHeight, Unit.Pixel);
        row.style.flexShrink.set(0);
        row.style.display.set(DisplayStyle.Flex);
        row.style.flexDirection.set(FlexDirection.Column);
        row.style.paddingTop.set(8);
        row.style.paddingBottom.set(8);
        row.style.marginBottom.set(8);
        return row;
    }

    private UILabel settingLabel(String text, int width, int size, boolean heading, int color) {
        UILabel label = new UILabel(text);
        label.setPivot(Pivot.UpperLeft);
        label.style.position.set(Position.Relative);
        label.style.marginLeft.set(10, Unit.Pixel);
        label.style.width.set(width, Unit.Percent);
        label.style.height.set(StyleKeyword.Auto);
        label.style.flexShrink.set(0);
        label.setFont(heading ? Font.DefaultBold : Font.Default);
        label.setFontSize(size);
        label.setFontColor(color);
        label.setTextAlign(TextAnchor.UpperLeft);
        label.setTextWrap(true);
        return label;
    }

    private OZUIElement row(AdminSettingsEntry entry) {
        OZUIElement row = wrappingRow(rowHeight(entry));
        row.setBackgroundColor(UITheme.color("row.background", 0x181713D8));
        row.setBorder(1);
        row.setBorderColor(UITheme.color("row.border", 0x7A5D2AFF));

        UILabel title = settingLabel(settingText(entry, "LABEL", entry.getLabel()), 41, 13, true, UITheme.color("text.primary", 0xF4F0E6FF));
        title.style.marginBottom.set(4, Unit.Pixel);
        row.addChild(title);
        String description = rowDescription(entry);
        if (!description.isBlank()) {
            row.addChild(settingLabel(description, 41, 12, false, UITheme.color("text.muted", 0xC8C0B2FF)));
        }

        if (entry.isSensitive()) {
            row.addChild(readOnlyValue(t().get("tc.plugin.settings.hidden", uiPlayer)));
            return row;
        }

        if (!entry.isEditable()) {
            row.addChild(readOnlyValue(entry.getValue()));
            return row;
        }

        if (entry.getType() == AdminSettingsType.BOOLEAN) {
            row.addChild(booleanSwitch(entry));
            return row;
        }

        if (entry.getType() == AdminSettingsType.SELECT) {
            addChoiceGrid(row, entry);
            return row;
        }

        boolean multiline = entry.getType() == AdminSettingsType.TEXT;
        if (multiline && entry.getValue().length() > TEXT_LIMIT) {
            UILabel warning = settingLabel(t().get("tc.plugin.settings.text.storedTooLong", uiPlayer)
                    .replace("PH_COUNT", Integer.toString(entry.getValue().length()))
                    .replace("PH_LIMIT", Integer.toString(TEXT_LIMIT)), 49, 12, false, UITheme.color("text.accent", 0xF2C766FF));
            warning.style.position.set(Position.Absolute);
            warning.style.left.set(46, Unit.Percent);
            warning.style.top.set(12, Unit.Pixel);
            row.addChild(warning);
            return row;
        }

        TextEditor textEditor = multiline ? new TextEditor(entry.getValue()) : null;
        UITextField input = input(entry, textEditor);
        row.addChild(input);
        if (entry.getType() == AdminSettingsType.COLOR) {
            input.style.width.set(17, Unit.Percent);
            AdvancedButton swatch = actionButton(preview(entry.getValue()));
            swatch.setPivot(Pivot.MiddleLeft);
            swatch.setAbsolute();
            swatch.style.left.set(64, Unit.Percent);
            swatch.style.top.set(50, Unit.Percent);
            swatch.style.width.set(10, Unit.Percent);
            swatch.setClickAction(event -> {
                if (event.getPlayer() != uiPlayer || !uiPlayer.isAdmin()) return;
                input.getCurrentText(uiPlayer, current -> {
                    if (!uiPlayer.isAdmin() || !isAttachedToOverlay(row)) return;
                    uiPlayer.showColorPicker(settingText(entry, "LABEL", entry.getLabel()), pickerRgba(current), value -> {
                        if (value == null || !uiPlayer.isAdmin() || !isAttachedToOverlay(row)) return;
                        String selected = pickerHex(value);
                        input.setText(selected);
                        swatch.setText(preview(selected));
                    });
                });
            });
            row.addChild(swatch);
        }
        if (textEditor != null) row.addChild(textEditor.counter);
        AdvancedButton saveButton = actionButton(t().get(
                textEditor == null ? "tc.plugin.settings.save" : "tc.plugin.settings.text.edit", uiPlayer));
        saveButton.setPivot(Pivot.MiddleRight);
        saveButton.setAbsolute();
        saveButton.style.right.set(2, Unit.Percent);
        saveButton.style.maxWidth.set(22, Unit.Percent);
        saveButton.style.top.set(50, Unit.Percent);
        saveButton.setClickAction(event -> {
            if (!uiPlayer.isAdmin() || event.getPlayer() != uiPlayer) return;
            input.getCurrentText(uiPlayer, value -> {
                if (!uiPlayer.isAdmin() || !isAttachedToOverlay(row)) return;
                if (textEditor != null && !textEditor.editing) {
                    if (!sameText(textEditor.savedValue, value)) {
                        uiPlayer.sendTextMessage(t().get("tc.plugin.settings.text.incomplete", uiPlayer));
                        return;
                    }
                    textEditor.editing = true;
                    textEditor.setReadOnly(false);
                    saveButton.setText(t().get("tc.plugin.settings.save", uiPlayer));
                    return;
                }
                if (textEditor != null && value != null && value.length() > TEXT_LIMIT) {
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.text.tooLong", uiPlayer)
                            .replace("PH_LIMIT", Integer.toString(TEXT_LIMIT)));
                    return;
                }
                if (textEditor != null) {
                    if (sameText(textEditor.savedValue, value)) return;
                    if (!textEditor.hasConfirmedEdit(value)) {
                        uiPlayer.sendTextMessage(t().get("tc.plugin.settings.text.unconfirmed", uiPlayer));
                        return;
                    }
                }
                if (!isValidValue(entry, value)) {
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.invalid", uiPlayer)
                            .replace("PH_SETTING_KEY", entry.getKey()));
                    return;
                }
                if (entry.write(value)) {
                    if (textEditor != null) textEditor.savedValue = value;
                    adminSettings.reload();
                    if (entry.getType() == AdminSettingsType.COLOR) refreshOverlay.run();
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.saved", uiPlayer)
                            .replace("PH_SETTING_KEY", entry.getKey()));
                } else {
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.save.failed", uiPlayer)
                            .replace("PH_SETTING_KEY", entry.getKey()));
                }
            });
        });
        row.addChild(saveButton);

        return row;
    }

    private boolean isAttachedToOverlay(UIElement row) {
        for (UIElement parent = row.getParent(); parent != null; parent = parent.getParent()) {
            if (parent == this) return getParent() != null;
        }
        return false;
    }

    private int rowHeight(AdminSettingsEntry entry) {
        if (entry.getType() == AdminSettingsType.SELECT) {
            int columns = choiceGridColumns(entry);
            return Math.max(74, 11 + ((entry.getOptions().size() + columns - 1) / columns) * 31);
        }
        if (entry.getType() == AdminSettingsType.TEXT) {
            return 154;
        }
        return 74;
    }

    private int choiceGridColumns(AdminSettingsEntry entry) {
        List<String> options = entry.getOptions();
        if (options.isEmpty()) return 1;
        if (options.stream().anyMatch(option -> settingOptionText(entry, option).length() > 12)) return 2;
        return Math.min(4, options.size());
    }

    private void addChoiceGrid(OZUIElement row, AdminSettingsEntry entry) {
        List<String> options = entry.getOptions();
        int columns = choiceGridColumns(entry);
        float cellWidth = 52f / columns;
        for (int index = 0; index < options.size(); index++) {
            String option = options.get(index);
            boolean selected = option.equals(entry.getValue());
            AdvancedButton button = selected
                    ? AdvancedButtonFactory.ok(settingOptionText(entry, option), null)
                    : AdvancedButtonFactory.defaultButton(settingOptionText(entry, option), null);
            button.setPivot(Pivot.UpperLeft);
            button.style.position.set(Position.Absolute);
            button.style.left.set(46 + (index % columns) * cellWidth, Unit.Percent);
            button.style.top.set(7 + (index / columns) * 31, Unit.Pixel);
            button.style.width.set(cellWidth - 1, Unit.Percent);
            button.style.height.set(27, Unit.Pixel);
            button.setClickAction(event -> {
                if (selected) return;
                if (entry.write(option)) {
                    adminSettings.reload();
                    refreshOverlay.run();
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.saved", uiPlayer)
                            .replace("PH_SETTING_KEY", entry.getKey()));
                } else {
                    uiPlayer.sendTextMessage(t().get("tc.plugin.settings.save.failed", uiPlayer)
                            .replace("PH_SETTING_KEY", entry.getKey()));
                }
            });
            row.addChild(button);
        }
    }

    private SwitchButton booleanSwitch(AdminSettingsEntry entry) {
        boolean currentValue = Boolean.parseBoolean(entry.getValue());
        SwitchButton toggle = new SwitchButton(currentValue, t().get("tc.ui.btn.off", uiPlayer),
                t().get("tc.ui.btn.on", uiPlayer), newValue -> {
            if (!uiPlayer.isAdmin()) return;
            if (entry.write(Boolean.toString(newValue))) {
                if (!MapLayerSettings.isLayerEntry(entry)) adminSettings.reload();
                uiPlayer.sendTextMessage(t().get("tc.plugin.settings.saved", uiPlayer)
                        .replace("PH_SETTING_KEY", entry.getKey()));
            } else {
                uiPlayer.sendTextMessage(t().get("tc.plugin.settings.save.failed", uiPlayer)
                        .replace("PH_SETTING_KEY", entry.getKey()));
            }
        });
        toggle.setPivot(Pivot.MiddleRight);
        toggle.style.position.set(Position.Absolute);
        toggle.style.right.set(18, Unit.Pixel);
        toggle.style.top.set(50, Unit.Percent);
        return toggle;
    }

    private UITextField input(AdminSettingsEntry entry, TextEditor textEditor) {
        UITextField input = textEditor == null ? new UITextField(entry.getValue()) : textEditor;
        input.setPivot(textEditor == null ? Pivot.MiddleLeft : Pivot.UpperLeft);
        input.style.position.set(Position.Absolute);
        input.style.left.set(46, Unit.Percent);
        if (textEditor == null) {
            input.style.top.set(50, Unit.Percent);
        } else {
            input.style.top.set(12, Unit.Pixel);
        }
        input.style.width.set(28, Unit.Percent);
        input.style.height.set(entry.getType() == AdminSettingsType.TEXT ? 104 : 34, Unit.Pixel);
        input.setFontSize(13);
        input.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        input.setMaxCharacters(entry.getType() == AdminSettingsType.TEXT ? TEXT_LIMIT + 1
                : entry.getType() == AdminSettingsType.STRING ? 160 : 24);
        input.setMultiLine(entry.getType() == AdminSettingsType.TEXT);
        input.setBackgroundColor(UITheme.color("input.background", 0x10100EE8));
        input.setBorder(1);
        input.setBorderColor(UITheme.color("input.border", 0x5E4A25FF));
        if (entry.getType() == AdminSettingsType.INTEGER) {
            registerIntegerInput(input);
        }
        return input;
    }

    private final class TextEditor extends UITextField {
        private final UILabel counter;
        private boolean editing;
        private String savedValue;
        private String confirmedEdit;

        private TextEditor(String stored) {
            super(stored);
            savedValue = stored;
            setReadOnly(true);
            counter = settingLabel("", 28, 12, false, UITheme.color("text.muted", 0xC8C0B2FF));
            counter.style.position.set(Position.Absolute);
            counter.style.marginLeft.set(0, Unit.Pixel);
            counter.style.left.set(46, Unit.Percent);
            counter.style.top.set(120, Unit.Pixel);
            updateCount(stored);
        }

        private void recordEdit(Player player, String value) {
            if (player != uiPlayer || !player.isAdmin() || !editing) return;
            confirmedEdit = value;
            updateCount(value);
        }

        private void updateCount(String value) {
            counter.setText(t().get("tc.plugin.settings.text.counter", uiPlayer)
                    .replace("PH_COUNT", Integer.toString(nullSafe(value).length()))
                    .replace("PH_LIMIT", Integer.toString(TEXT_LIMIT)));
        }

        private boolean hasConfirmedEdit(String value) {
            // Merely opening the native field must never save a client-side truncation.
            return confirmedEdit != null && confirmedEdit.equals(value);
        }
    }

    public static void handleTextFieldChange(PlayerUITextFieldChangeEvent event) {
        if (event == null || event.getUITextField() == null) {
            return;
        }
        if (event.getUITextField() instanceof TextEditor textEditor) {
            textEditor.recordEdit(event.getPlayer(), event.getNewText());
            return;
        }
        synchronized (INTEGER_INPUT_IDS) {
            if (!INTEGER_INPUT_IDS.contains(event.getUITextField().getID())) {
                return;
            }
        }

        String sanitizedText = integerInputText(event.getNewText());
        if (!sanitizedText.equals(nullSafe(event.getNewText()))) {
            event.getUITextField().setText(sanitizedText);
        }
    }

    private static void registerIntegerInput(UITextField input) {
        synchronized (INTEGER_INPUT_IDS) {
            INTEGER_INPUT_IDS.add(input.getID());
        }
    }

    private UILabel readOnlyValue(String text) {
        UILabel value = new UILabel(text == null ? "" : text);
        value.setPivot(Pivot.MiddleRight);
        value.style.position.set(Position.Absolute);
        value.style.right.set(1, Unit.Pixel);
        value.style.top.set(50, Unit.Percent);
        value.style.width.set(25, Unit.Percent);
        value.style.height.set(34, Unit.Pixel);
        value.setFontSize(13);
        value.setFontColor(UITheme.color("text.secondary", 0xD8D0C0FF));
        value.setTextAlign(TextAnchor.MiddleLeft);
        value.setTextWrap(false);
        return value;
    }

    private AdvancedButton actionButton(String label) {
        AdvancedButton button = AdvancedButtonFactory.defaultButton(label, null);
        button.setSize(92, 32, false);
        return button;
    }

    private UILabel messageLabel(String text) {
        UILabel label = new UILabel(text);
        label.setPivot(Pivot.UpperLeft);
        label.style.width.set(90, Unit.Percent);
        label.style.height.set(40, Unit.Pixel);
        label.setFontSize(15);
        label.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        label.setTextAlign(TextAnchor.MiddleLeft);
        label.setTextWrap(true);
        return label;
    }

    private String rowDescription(AdminSettingsEntry entry) {
        String description = settingText(entry, "DESC", entry.getDescription());
        if (entry.getDefaultValue().isBlank()) {
            return description;
        }
        String defaultText = t().get("tc.plugin.settings.default", uiPlayer)
                .replace("PH_DEFAULT_VALUE", entry.getDefaultValue());
        if (description.isBlank()) {
            return defaultText;
        }
        return description + " " + defaultText;
    }

    private String pluginText(String textOrKey) {
        if (textOrKey == null || textOrKey.isBlank()) {
            return "";
        }
        return pluginI18n().get(textOrKey, uiPlayer);
    }

    private String settingText(AdminSettingsEntry entry, String suffix, String fallback) {
        if (MapLayerSettings.isLayerEntry(entry) || "registeredMapLayers".equals(entry.getKey())) return fallback;
        String canonicalKey = "tc.setting." + canonicalSettingKey(entry.getKey()) + "." + suffix.toLowerCase();
        String canonicalText = pluginText(canonicalKey);
        if (!canonicalKey.equals(canonicalText)) {
            return canonicalText;
        }
        String generatedKey = "tc.setting." + normalizeSettingKey(entry.getKey()).toLowerCase() + "."
                + suffix.toLowerCase();
        String generatedText = pluginText(generatedKey);
        if (!generatedKey.equals(generatedText)) {
            return generatedText;
        }
        String explicitText = pluginText(fallback);
        return fallback == null || fallback.equals(explicitText) ? (fallback == null ? "" : fallback) : explicitText;
    }

    private String settingOptionText(AdminSettingsEntry entry, String option) {
        String canonicalKey = "tc.setting." + canonicalSettingKey(entry.getKey()) + ".option."
                + normalizeSettingKey(option).toLowerCase();
        String canonicalText = pluginText(canonicalKey);
        if (!canonicalKey.equals(canonicalText)) return canonicalText;
        String key = "tc.setting." + normalizeSettingKey(entry.getKey()).toLowerCase() + ".option."
                + normalizeSettingKey(option).toLowerCase();
        String translated = pluginText(key);
        return key.equals(translated) ? option : translated;
    }

    private String normalizeSettingKey(String key) {
        return key == null ? "" : key.trim().replaceAll("[^A-Za-z0-9]+", "_").toUpperCase();
    }

    private String canonicalSettingKey(String key) {
        return key == null ? "" : key.trim().replaceAll("[^A-Za-z0-9.]+", "_").toLowerCase();
    }

    static int rgb(String hex) {
        if (hex == null || !hex.matches("#(?:[a-fA-F0-9]{3}|[a-fA-F0-9]{6})")) return 0xFFFFFF;
        String digits = hex.substring(1);
        return Integer.parseInt(digits.length() == 3 ? digits.replaceAll("(.)", "$1$1") : digits, 16);
    }

    // The native picker returns RRGGBBAA. RGB settings have no editable alpha.
    static int pickerRgba(String hex) {
        return (rgb(hex) << 8) | 0xFF;
    }

    static String pickerHex(int rgba) {
        return String.format("#%06X", rgba >>> 8);
    }

    private static String preview(String hex) {
        return String.format("<color=#%06X>■■</color>", rgb(hex));
    }

    static boolean isValidValue(AdminSettingsEntry entry, String value) {
        if (value == null) {
            return false;
        }
        if (entry.getType() == AdminSettingsType.COLOR) {
            if (value.isEmpty()) return entry.getDefaultValue().isEmpty();
            return value.matches("#(?:[a-fA-F0-9]{3}|[a-fA-F0-9]{6})");
        }
        if (entry.getType() == AdminSettingsType.TEXT) {
            return value.length() <= TEXT_LIMIT;
        }
        if (entry.getType() == AdminSettingsType.BOOLEAN) {
            return "true".equalsIgnoreCase(value) || "false".equalsIgnoreCase(value);
        }
        if (entry.getType() == AdminSettingsType.INTEGER) {
            try {
                Integer.parseInt(value);
                return true;
            } catch (NumberFormatException ex) {
                return false;
            }
        }
        if (entry.getType() == AdminSettingsType.DECIMAL) {
            try {
                return Double.isFinite(Double.parseDouble(value));
            } catch (NumberFormatException ex) {
                return false;
            }
        }
        if (entry.getType() == AdminSettingsType.SELECT) {
            return entry.getOptions().contains(value);
        }
        return true;
    }

    private static String integerInputText(String value) {
        String text = nullSafe(value);
        StringBuilder sanitized = new StringBuilder();
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (Character.isDigit(character)) {
                sanitized.append(character);
            } else if (character == '-' && i == 0) {
                sanitized.append(character);
            }
        }
        return sanitized.toString();
    }

    static boolean sameText(String first, String second) {
        return first != null && second != null
                && first.replace("\r\n", "\n").equals(second.replace("\r\n", "\n"));
    }

    private static String nullSafe(String value) {
        return value == null ? "" : value;
    }
}
