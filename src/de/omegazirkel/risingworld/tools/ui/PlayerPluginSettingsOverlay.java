package de.omegazirkel.risingworld.tools.ui;

import de.omegazirkel.risingworld.tools.ui.theme.UITheme;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.PluginUpdateService;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import net.risingworld.api.Server;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.UITarget;
import net.risingworld.api.ui.UILabel;
import net.risingworld.api.ui.UIScrollView;
import net.risingworld.api.ui.UIScrollView.ScrollViewMode;
import net.risingworld.api.ui.style.Font;
import net.risingworld.api.ui.style.Pivot;
import net.risingworld.api.ui.style.Position;
import net.risingworld.api.ui.style.TextAnchor;
import net.risingworld.api.ui.style.Unit;

public class PlayerPluginSettingsOverlay extends OverlayBackPanel {
    private static final String TAB_SETTINGS = "settings";
    private static final String TAB_DATA = "data";
    private static final String TAB_RELEASE_NOTES = "releaseNotes";
    private static final String TAB_PLUGIN_SETTINGS = "pluginSettings";
    private static final String TAB_EXTERNAL_NOTES = "externalNotes";
    private static final String TAB_EXTERNAL_DATA = "externalData";

    private static I18n t() {
        return I18n.getInstance(OZTools.name);
    }

    private static final PluginUiRegistry<PlayerPluginSettings> playerPluginSettings = new PluginUiRegistry<>();
    private static final PluginUiRegistry<PlayerPluginData> playerPluginData = new PluginUiRegistry<>();
    private static final PluginUiRegistry<PlayerPluginAdminSettings> playerPluginAdminSettings = new PluginUiRegistry<>();

    private enum Category { OZ, OTHERS }

    static final float PANEL_WIDTH = 90f;
    static final float SIDEBAR_WIDTH = 17.6f;
    private static final float SIDEBAR_SHARE = 100f * SIDEBAR_WIDTH / PANEL_WIDTH;
    private static final int TAB_TOP = 8;
    private static final int TAB_HEIGHT = 42;
    private static final float NAV_LIST_TOP = 5f;
    private static final float PAGE_CONTROL_HEIGHT = 4.5f;
    private static final float FOOTER_BUTTON_HEIGHT = 4.5f;
    private static final float CLOSE_BUTTON_HEIGHT = 4f;
    private static final float CLOSE_BUTTON_TOP = 100f - CLOSE_BUTTON_HEIGHT;
    private static final float UPDATE_CHECK_TOP = CLOSE_BUTTON_TOP - FOOTER_BUTTON_HEIGHT;
    private static final float UPDATE_ALL_TOP = UPDATE_CHECK_TOP - FOOTER_BUTTON_HEIGHT;
    private static final float NAV_LIST_BOTTOM = UPDATE_ALL_TOP - PAGE_CONTROL_HEIGHT;

    private UIElement navSidebar;
    private UIElement navList;
    private UIElement tabBar;
    private UIElement content;
    private PluginUiRegistry.Entry<?> displayedEntry;

    private final Map<Category, String> categorySelections = new EnumMap<>(Category.class);
    private Category category = Category.OZ;
    private int page;
    private int previousPageSize;
    private String selectedPlugin;
    private String selectedTab = TAB_SETTINGS;

    public PlayerPluginSettingsOverlay(Player uiPlayer) {
        super(uiPlayer);

        // Main container
        UIElement containerPanel = new UIElement();
        containerPanel.setPivot(Pivot.MiddleCenter);
        containerPanel.setSize(PANEL_WIDTH, 78, true);
        containerPanel.setPosition(50, 52, true);
        UITheme.applyBackground(containerPanel, "navigation.panelBackground", 0x10100EE8);
        containerPanel.setBorderColor(UITheme.color("navigation.containerBorder", 0xB8913CFF));
        containerPanel.setBorder(1);
        this.addChild(containerPanel);

        // navigation bar
        this.navSidebar = new UIElement();
        this.navSidebar.setPivot(Pivot.UpperLeft);
        this.navSidebar.setSize(SIDEBAR_SHARE, 100, true);
        this.navSidebar.style.borderRightWidth.set(1);
        this.navSidebar.style.borderRightColor.set(UITheme.color("button.primary.border", 0x8A6A2DFF));
        containerPanel.addChild(this.navSidebar);

        this.navList = new UIElement();
        this.navList.setPivot(Pivot.UpperLeft);
        this.navList.setPosition(2, NAV_LIST_TOP, true);
        this.navList.setSize(96, NAV_LIST_BOTTOM - NAV_LIST_TOP, true);

        // content panel
        UIElement contentPanel = new UIElement();
        contentPanel.setPivot(Pivot.UpperLeft);
        contentPanel.setPosition(SIDEBAR_SHARE, 0, true);
        contentPanel.setSize(100 - SIDEBAR_SHARE, 100, true);
        containerPanel.addChild(contentPanel);

        this.tabBar = new UIElement();
        this.tabBar.setPivot(Pivot.UpperLeft);
        this.tabBar.style.position.set(Position.Absolute);
        this.tabBar.style.left.set(4, Unit.Percent);
        this.tabBar.style.top.set(TAB_TOP, Unit.Pixel);
        this.tabBar.style.width.set(92, Unit.Percent);
        this.tabBar.style.height.set(TAB_HEIGHT, Unit.Pixel);
        contentPanel.addChild(this.tabBar);

        this.content = new UIElement();
        this.content.setPivot(Pivot.UpperLeft);
        this.content.style.position.set(Position.Absolute);
        this.content.style.left.set(0, Unit.Pixel);
        this.content.style.right.set(0, Unit.Pixel);
        this.content.style.top.set(TAB_TOP + TAB_HEIGHT, Unit.Pixel);
        this.content.style.bottom.set(0, Unit.Pixel);
        contentPanel.addChild(this.content);

        updateUI();
    }

    public void updateUI() {
        navSidebar.removeAllChilds();
        navList.removeAllChilds();
        navSidebar.addChild(navList);
        tabBar.removeAllChilds();

        List<String> labels = categoryLabels(category);
        int pageSize = ToolsPlayerPreferences.pluginPageSize(uiPlayer);
        int total = pageCount(labels.size(), pageSize);
        if (previousPageSize != pageSize && selectedPlugin != null && labels.contains(selectedPlugin)) {
            page = labels.indexOf(selectedPlugin) / pageSize;
        }
        previousPageSize = pageSize;
        page = Math.clamp(page, 0, total - 1);
        int start = page * pageSize;
        List<String> visible = labels.subList(start, Math.min(start + pageSize, labels.size()));
        if (selectedPlugin == null || !visible.contains(selectedPlugin)) {
            selectedPlugin = visible.isEmpty() ? null : visible.getFirst();
            selectedTab = TAB_SETTINGS;
        }
        if (selectedPlugin != null) categorySelections.put(category, selectedPlugin);

        addCategory(Category.OZ, 0, "tc.tab.catalog.oz");
        addCategory(Category.OTHERS, 50, "tc.tab.catalog.others");
        addPagination(total);
        if (TAB_PLUGIN_SETTINGS.equals(selectedTab) && !canShowPluginSettingsTab(selectedPlugin)) {
            selectedTab = TAB_SETTINGS;
        }
        if (TAB_EXTERNAL_DATA.equals(selectedTab) && !OZTools.name.equals(selectedPlugin)) {
            selectedTab = TAB_SETTINGS;
        }
        if (TAB_RELEASE_NOTES.equals(selectedTab) && !canShowReleaseNotesTab(selectedPlugin)) selectedTab = TAB_SETTINGS;
        if (TAB_EXTERNAL_NOTES.equals(selectedTab) && !isExternalPlugin(selectedPlugin)) selectedTab = TAB_SETTINGS;
        if (TAB_SETTINGS.equals(selectedTab) && isExternalOnly(selectedPlugin)) {
            selectedTab = canShowReleaseNotesTab(selectedPlugin) ? TAB_RELEASE_NOTES : TAB_EXTERNAL_NOTES;
        }
        // fill navigation bar for every playerPluginSettings
        int navIndex = 0;
        float rowHeight = 100f / ToolsPlayerPreferences.DEFAULT_PLUGIN_PAGE_SIZE;
        for (String pluginLabel : visible) {
            AdvancedButton navButton = AdvancedButtonFactory.custom(new AdvancedButtonState(
                    AdvancedBaseButton.State.DEFAULT,
                    pluginLabel.equals(selectedPlugin) ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("separator.secondary", 0x5E4A25FF),
                    pluginLabel.equals(selectedPlugin) ? UITheme.color("navigation.activeBackground", 0x3A2D18D8) : UITheme.color("navigation.background", 0x181713C8),
                    UITheme.color("text.primary", 0xF4F0E6FF), UITheme.color("navigation.activeBorder", 0xD7AE55FF), UITheme.color("navigation.hover", 0x2A2419E8), "", null));
            navButton.setPivot(Pivot.UpperLeft);
            navButton.setPosition(0, navIndex++ * rowHeight + rowHeight * 0.06f, true);
            navButton.setSize(100, rowHeight * 0.86f, true);
            navButton.setBackgroundColor(pluginLabel.equals(selectedPlugin) ? UITheme.color("navigation.activeBackground", 0x3A2D18D8) : UITheme.color("navigation.background", 0x181713C8));
            navButton.setHoverBackgroundColor(UITheme.color("navigation.hover", 0x2A2419E8));
            navButton.setPadding(8);
            navButton.setBorder(1);
            navButton.setBorderColor(pluginLabel.equals(selectedPlugin) ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("separator.secondary", 0x5E4A25FF));
            navButton.setHoverBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
            navButton.style.borderBottomWidth.set(1);
            navButton.style.borderBottomColor.set(UITheme.color("separator.secondary", 0x5E4A25FF));
            UILabel btnLabel = new UILabel(pluginLabel);
            btnLabel.setPivot(Pivot.MiddleLeft);
            btnLabel.setPosition(8, 50, true);
            btnLabel.setSize(62, 100, true);
            btnLabel.setFontSize(13);
            btnLabel.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
            btnLabel.setTextAlign(TextAnchor.MiddleLeft);
            UILabel versionLabel = new UILabel(formatVersion(pluginLabel));
            versionLabel.setPivot(Pivot.MiddleRight);
            versionLabel.setPosition(96, 50, true);
            versionLabel.setSize(26, 100, true);
            versionLabel.setFontSize(12);
            versionLabel.setFontColor(versionColor(pluginLabel));
            versionLabel.setTextAlign(TextAnchor.MiddleRight);
            navButton.setClickAction(event -> {
                selectedPlugin = pluginLabel;
                if (!playerPluginSettings.containsKey(pluginLabel) && canShowReleaseNotesTab(pluginLabel)) {
                    selectedTab = TAB_RELEASE_NOTES;
                } else {
                    selectedTab = TAB_SETTINGS;
                }
                updateUI();
            });
            navButton.addChild(btnLabel);
            navButton.addChild(versionLabel);
            navList.addChild(navButton);
        }
        addNavigationFooter();

        content.removeAllChilds();
        displayedEntry = null;
        if (selectedPlugin == null) {
            content.addChild(centeredMessage(t().get("tc.tab.catalog.empty", uiPlayer)));
            return;
        }

        List<String> tabs = new ArrayList<>();
        if (isExternalPlugin(selectedPlugin)) tabs.add(TAB_EXTERNAL_NOTES);
        if (!isExternalOnly(selectedPlugin)) {
            tabs.add(TAB_SETTINGS);
            tabs.add(TAB_DATA);
        }
        if (canShowReleaseNotesTab(selectedPlugin)) tabs.add(TAB_RELEASE_NOTES);
        if (canShowPluginSettingsTab(selectedPlugin)) tabs.add(TAB_PLUGIN_SETTINGS);
        if (OZTools.name.equals(selectedPlugin)) tabs.add(TAB_EXTERNAL_DATA);
        if (!tabs.contains(selectedTab)) selectedTab = tabs.getFirst();

        float step = Math.min(20f, 100f / tabs.size());
        for (int i = 0; i < tabs.size(); i++) {
            String tab = tabs.get(i);
            String key = switch (tab) {
                case TAB_SETTINGS -> "tc.tab.settings";
                case TAB_DATA -> "tc.tab.data";
                case TAB_RELEASE_NOTES -> "tc.tab.release.notes";
                case TAB_PLUGIN_SETTINGS -> "tc.tab.plugin.settings";
                case TAB_EXTERNAL_DATA -> "tc.tab.external.data";
                default -> "tc.tab.external.notes";
            };
            AdvancedButton button = navigationButton(t().get(key, uiPlayer), tab.equals(selectedTab), true, () -> {
                selectedTab = tab;
                updateUI();
            });
            button.setPosition(i * step, 0, true);
            button.style.width.set(step - 0.8f, Unit.Percent);
            button.style.height.set(34, Unit.Pixel);
            tabBar.addChild(button);
        }

        // select content
        if (TAB_EXTERNAL_NOTES.equals(selectedTab)) {
            content.addChild(externalNotesContent(selectedPlugin));
        } else if (TAB_RELEASE_NOTES.equals(selectedTab)) {
            content.addChild(releaseNotesContent(selectedPlugin));
        } else if (TAB_PLUGIN_SETTINGS.equals(selectedTab)) {
            var entry = playerPluginAdminSettings.entry(selectedPlugin);
            if (entry != null) {
                AdminPluginSettingsPanel pluginSettingsContent = new AdminPluginSettingsPanel(uiPlayer, entry.provider,
                        this::updateUI);
                pluginSettingsContent.updateUI();
                display(entry, pluginSettingsContent);
            }
        } else if (TAB_EXTERNAL_DATA.equals(selectedTab)) {
            ToolsExternalDataConsentPanel consentContent = new ToolsExternalDataConsentPanel(uiPlayer, selectedPlugin);
            consentContent.updateUI();
            content.addChild(consentContent);
        } else if (TAB_DATA.equals(selectedTab)) {
            var entry = playerPluginData.entry(selectedPlugin);
            if (entry != null) {
                BasePlayerPluginDataPanel dataContent = entry.provider.createPlayerPluginDataUIElement(uiPlayer);
                dataContent.updateUI();
                display(entry, dataContent);
            } else {
                BasePlayerPluginDataPanel emptyContent = emptyDataContent(selectedPlugin);
                emptyContent.updateUI();
                content.addChild(emptyContent);
            }
        } else {
            var entry = playerPluginSettings.entry(selectedPlugin);
            if (entry == null) {
                content.addChild(emptySettingsContent(selectedPlugin));
                return;
            }
            BasePlayerPluginSettingsPanel settingsContent = entry.provider.createPlayerPluginSettingsUIElement(uiPlayer);
            settingsContent.updateUI();
            display(entry, settingsContent);
        }
    }

    private void display(PluginUiRegistry.Entry<?> entry, UIElement panel) {
        if (entry.isRetired()) return;
        content.addChild(panel);
        displayedEntry = entry;
    }

    private static void removeRetiredPanel(PluginUiRegistry.Entry<?> entry) {
        OZTools.dispatchPluginUiChange(() -> {
            for (Player player : Server.getAllPlayers()) {
                if (player != null && player.isConnected()
                        && player.getAttribute("tools.ui.overlay") instanceof PlayerPluginSettingsOverlay overlay
                        && overlay.displayedEntry == entry) {
                    overlay.content.removeAllChilds();
                    overlay.displayedEntry = null;
                }
            }
        });
    }

    public static void registerPlayerPluginSettings(PlayerPluginSettings pps) {
        playerPluginSettings.register(pps.pluginLabel, pps);
    }

    public static void registerPlayerPluginData(PlayerPluginData ppd) {
        playerPluginData.register(ppd.pluginLabel, ppd);
    }

    public static void registerPlayerPluginAdminSettings(PlayerPluginAdminSettings ppas) {
        playerPluginAdminSettings.register(ppas.pluginLabel, ppas);
    }

    /** Registers a provider with a cleanup action that applies only to this registration. */
    public static Runnable registerScopedPlayerPluginSettings(PlayerPluginSettings provider) {
        return playerPluginSettings.register(provider.pluginLabel, provider,
                PlayerPluginSettingsOverlay::removeRetiredPanel);
    }

    public static Runnable registerScopedPlayerPluginData(PlayerPluginData provider) {
        return playerPluginData.register(provider.pluginLabel, provider,
                PlayerPluginSettingsOverlay::removeRetiredPanel);
    }

    public static Runnable registerScopedPlayerPluginAdminSettings(PlayerPluginAdminSettings provider) {
        return playerPluginAdminSettings.register(provider.pluginLabel, provider,
                PlayerPluginSettingsOverlay::removeRetiredPanel);
    }

    public static void openManager(Player player) {
        detachManager(player);
        var overlay = new PlayerPluginSettingsOverlay(player);
        player.addUIElement(overlay, UITarget.Modal);
        player.setAttribute("tools.ui.overlay", overlay);
    }

    public static void detachManager(Player player) {
        // A connected player can retain an overlay from the previous class loader.
        Object previous = player.getAttribute("tools.ui.overlay");
        player.deleteAttribute("tools.ui.overlay");
        if (previous instanceof UIElement element) player.removeUIElement(element);
    }

    public void close() {
        if (uiPlayer.getAttribute("tools.ui.overlay") != this) return;
        uiPlayer.removeUIElement(this);
        uiPlayer.closeAllActiveUIWindows();
        uiPlayer.deleteAttribute("tools.ui.overlay");
    }

    private void addCategory(Category next, int x, String key) {
        AdvancedButton button = navigationButton(t().get(key, uiPlayer), category == next, true, () -> {
            if (category == next) return;
            category = next;
            selectedPlugin = categorySelections.get(next);
            int index = selectedPlugin == null ? 0 : categoryLabels(next).indexOf(selectedPlugin);
            page = Math.max(0, index) / ToolsPlayerPreferences.pluginPageSize(uiPlayer);
            selectedTab = TAB_SETTINGS;
            updateUI();
        });
        button.setPosition(x, 0, true);
        button.setSize(50, NAV_LIST_TOP, true);
        navSidebar.addChild(button);
    }

    private void addNavigationFooter() {
        boolean admin = uiPlayer.isAdmin();
        List<String> updates = admin ? pendingUpdates() : List.of();
        addFooterButton("tc.plugin.update.all.action", 0, UPDATE_ALL_TOP, 100, FOOTER_BUTTON_HEIGHT,
                admin, updates.size() >= 2, true,
                () -> showAllUpdatesConfirmation(updates));
        addFooterButton("tc.plugin.update.check.action", 0, UPDATE_CHECK_TOP, 50, FOOTER_BUTTON_HEIGHT,
                admin, admin, false,
                () -> OZTools.checkPluginUpdates(uiPlayer, this::redrawIfOpen));
        addFooterButton("tc.tab.catalog.refresh", 50, UPDATE_CHECK_TOP, 50, FOOTER_BUTTON_HEIGHT,
                admin, admin, false,
                () -> OZTools.refreshPluginCatalog(uiPlayer, this::redrawIfOpen));
        addFooterButton("tc.btn.close", 0, CLOSE_BUTTON_TOP, 100, CLOSE_BUTTON_HEIGHT,
                true, true, false, this::close);
    }

    private void redrawIfOpen() {
        if (uiPlayer.getAttribute("tools.ui.overlay") == this) updateUI();
    }

    private void addFooterButton(String key, float left, float top, float width, float height,
            boolean permitted, boolean enabled, boolean updateAll, Runnable action) {
        String label = t().get(key, uiPlayer);
        if (!permitted) {
            label = t().get("tc.tab.catalog.adminOnly", uiPlayer).replace("PH_ACTION", label);
        }
        int background = enabled
                ? (updateAll ? UITheme.color("button.action.background", 0x7A3018E8)
                        : UITheme.color("button.primary.background", 0x201B13D8))
                : UITheme.color("button.disabled.background", 0x252525DD);
        int border = UITheme.color(enabled && updateAll ? "navigation.activeBorder" : "button.primary.border",
                enabled && updateAll ? 0xD7AE55FF : 0x8A6A2DFF);
        int textColor = enabled ? UITheme.color("button.primary.text", 0xF4F0E6FF)
                : UITheme.color("text.disabled", 0x8B8170FF);
        int hover = enabled
                ? (updateAll ? UITheme.color("button.action.hoverBackground", 0xA84722FF)
                        : UITheme.color("button.primary.hoverBackground", 0x342915E8))
                : background;
        AdvancedButton button = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, border, background, textColor,
                enabled ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : border, hover,
                label, enabled ? event -> action.run() : null));
        button.setClickable(enabled);
        if (width < 100 || !permitted) {
            button.setLabelFontSize(12);
            button.setLabelWrap(true);
        }
        button.setTextTooltip(label);
        button.setPivot(Pivot.UpperLeft);
        button.setPosition(left, top, true);
        button.setSize(width, height, true);
        navSidebar.addChild(button);
    }

    private void addPagination(int total) {
        addPageButton("‹", "tc.tab.catalog.previous", 0, -1, page > 0);
        addPageButton("›", "tc.tab.catalog.next", 80, 1, page + 1 < total);
        UILabel indicator = new UILabel((page + 1) + " / " + total);
        indicator.setPivot(Pivot.UpperLeft);
        indicator.setPosition(20, NAV_LIST_BOTTOM, true);
        indicator.setSize(60, PAGE_CONTROL_HEIGHT, true);
        indicator.setFontSize(13);
        indicator.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        indicator.setTextAlign(TextAnchor.MiddleCenter);
        navSidebar.addChild(indicator);
    }

    private void addPageButton(String text, String key, int x, int delta, boolean enabled) {
        AdvancedButton button = navigationButton(text, false, enabled, () -> {
            page += delta;
            updateUI();
        });
        button.setTextTooltip(t().get(key, uiPlayer));
        button.setPosition(x, NAV_LIST_BOTTOM, true);
        button.setSize(20, PAGE_CONTROL_HEIGHT, true);
        navSidebar.addChild(button);
    }

    private AdvancedButton navigationButton(String label, boolean active, boolean enabled, Runnable callback) {
        int border = active ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : UITheme.color("separator.secondary", 0x5E4A25FF);
        int background = active ? UITheme.color("navigation.activeBackground", 0x3A2D18D8) : UITheme.color("navigation.background", 0x181713C8);
        int textColor = !enabled ? UITheme.color("text.disabled", 0x8B8170FF) : active ? UITheme.color("text.accent", 0xF2C766FF) : UITheme.color("text.primary", 0xF4F0E6FF);
        AdvancedButton button = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT,
                border, background, textColor, enabled ? UITheme.color("navigation.activeBorder", 0xD7AE55FF) : border,
                enabled ? UITheme.color("navigation.hover", 0x2A2419E8) : background, label, enabled ? event -> callback.run() : null));
        button.setClickable(enabled);
        button.setPivot(Pivot.UpperLeft);
        return button;
    }

    static int pageCount(int entries, int size) {
        return Math.max(1, (entries + size - 1) / size);
    }

    private BasePlayerPluginDataPanel emptyDataContent(String pluginLabel) {
        return new BasePlayerPluginDataPanel(uiPlayer, pluginLabel) {
            @Override
            protected void redrawContent() {
                flexWrapper.removeAllChilds();
                flexWrapper.addChild(defaultEmptyStateLabel());
            }
        };
    }

    private UILabel emptySettingsContent(String pluginLabel) {
        return centeredMessage(t().get("tc.settings.empty", uiPlayer).replace("PH_PLUGIN_NAME", pluginLabel));
    }

    private UILabel centeredMessage(String text) {
        UILabel label = new UILabel(text);
        label.setPivot(Pivot.MiddleCenter);
        label.setPosition(50, 50, true);
        label.setFontSize(16);
        label.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        label.setTextAlign(TextAnchor.MiddleCenter);
        return label;
    }

    private UILabel externalNotesContent(String pluginLabel) {
        PluginUpdateService.InstalledPlugin plugin = installedPlugin(pluginLabel);
        String key = PluginUpdateService.isExternalCatalogPlugin(pluginLabel)
                ? "tc.plugin.external.catalog"
                : plugin != null && plugin.hasGitHubReleaseWebsite()
                        ? "tc.plugin.external.github" : "tc.plugin.external.no.github";
        UILabel label = new UILabel(t().get(key, uiPlayer).replace("PH_PLUGIN_NAME", pluginLabel));
        label.setPivot(Pivot.MiddleCenter);
        label.setPosition(50, 50, true);
        label.setSize(86, 48, true);
        label.setFontSize(15);
        label.setTextWrap(true);
        label.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        label.setTextAlign(TextAnchor.MiddleCenter);
        return label;
    }

    private UIElement releaseNotesContent(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        UIElement panel = new UIElement();
        panel.setPivot(Pivot.UpperLeft);
        panel.setSize(100, 100, true);

        UILabel title = new UILabel(t().get("tc.plugin.update.release.notes.title", uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.style.left.set(5, Unit.Percent);
        title.style.top.set(0, Unit.Pixel);
        title.style.width.set(90, Unit.Percent);
        title.style.height.set(32, Unit.Pixel);
        title.setFont(Font.DefaultBold);
        title.setFontSize(18);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        panel.addChild(title);

        UILabel subtitle = new UILabel(t().get("tc.plugin.update.release.notes.subtitle", uiPlayer)
                .replace("PH_PLUGIN_NAME", pluginLabel)
                .replace("PH_LATEST_VERSION", result == null || result.latestVersion().isBlank() ? "?" : result.latestVersion()));
        subtitle.setPivot(Pivot.UpperLeft);
        subtitle.style.left.set(5, Unit.Percent);
        subtitle.style.top.set(12, Unit.Pixel);
        subtitle.style.width.set(90, Unit.Percent);
        subtitle.style.height.set(24, Unit.Pixel);
        subtitle.setFontSize(14);
        subtitle.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        panel.addChild(subtitle);

        UIScrollView scroll = new UIScrollView(ScrollViewMode.Vertical);
        scroll.setPivot(Pivot.UpperLeft);
        scroll.style.left.set(4, Unit.Percent);
        scroll.style.top.set(50, Unit.Pixel);
        scroll.setSize(92, 68, true);
        scroll.style.borderTopWidth.set(1);
        scroll.style.borderTopColor.set(UITheme.color("separator.primary", 0x6A5228FF));
        scroll.style.paddingTop.set(12);
        scroll.style.paddingLeft.set(12);
        scroll.style.paddingRight.set(12);
        panel.addChild(scroll);

        String notes = result == null || result.releaseNotes().isBlank()
                ? t().get("tc.plugin.update.release.notes.empty", uiPlayer) : result.releaseNotes();
        UILabel notesLabel = new UILabel(notes.length() > 1800 ? notes.substring(0, 1800) + "..." : notes);
        notesLabel.setPivot(Pivot.UpperLeft);
        notesLabel.setPosition(0, 0, false);
        notesLabel.setSize(100, 220, true);
        notesLabel.setFontSize(13);
        notesLabel.setTextWrap(true);
        notesLabel.setFontColor(UITheme.color("text.secondaryLight", 0xE0D8C8FF));
        scroll.addChild(notesLabel);

        AdvancedButton checkPlugin = AdvancedButtonFactory.defaultButton(t().get("tc.plugin.update.check.plugin.action", uiPlayer),
                event -> OZTools.checkPluginUpdate(pluginLabel, uiPlayer, this::updateUI));
        checkPlugin.setPivot(Pivot.LowerLeft);
        checkPlugin.setPosition(5, 94, true);
        checkPlugin.setSize(220, 34, false);
        checkPlugin.setBackgroundColor(UITheme.color("button.primary.background", 0x201B13D8));
        checkPlugin.setHoverBackgroundColor(UITheme.color("button.primary.hoverBackground", 0x342915E8));
        checkPlugin.setBorder(1);
        checkPlugin.setBorderColor(UITheme.color("button.primary.border", 0x8A6A2DFF));
        checkPlugin.setHoverBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        panel.addChild(checkPlugin);

        boolean primaryAction = updateAvailable(pluginLabel) || installAvailable(pluginLabel) || installing(pluginLabel)
                || reinstallAvailable(pluginLabel);
        if (primaryAction) {
            AdvancedButton updateButton = AdvancedButtonFactory.danger(installing(pluginLabel)
                    ? t().get("tc.plugin.update.installing", uiPlayer)
                    : installAvailable(pluginLabel) ? t().get("tc.plugin.update.install.action", uiPlayer)
                            : updateAvailable(pluginLabel) ? t().get("tc.plugin.update.action", uiPlayer)
                                    : t().get("tc.plugin.update.reinstall.action", uiPlayer), event -> {
                                        if (reinstallAvailable(pluginLabel)) showReinstallConfirmation();
                                        else showUpdateConfirmation();
                                    });
            updateButton.setPivot(Pivot.LowerLeft);
            updateButton.setPosition(0, 94, true);
            updateButton.style.left.set(290, Unit.Pixel);
            updateButton.setSize(180, 34, false);
            updateButton.setBackgroundColor(UITheme.color("button.action.background", 0x7A3018E8));
            updateButton.setHoverBackgroundColor(UITheme.color("button.action.hoverBackground", 0xA84722FF));
            updateButton.setBorder(1);
            updateButton.setBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
            updateButton.setHoverBorderColor(UITheme.color("text.accent", 0xF2C766FF));
            if (installing(pluginLabel)) updateButton.setClickable(false);
            panel.addChild(updateButton);
        }

        if (uninstallAvailable(pluginLabel)) {
            AdvancedButton uninstallButton = AdvancedButtonFactory.danger(
                    t().get("tc.plugin.update.uninstall.action", uiPlayer), event -> showUninstallConfirmation());
            uninstallButton.setPivot(Pivot.LowerLeft);
            uninstallButton.setPosition(0, 94, true);
            uninstallButton.style.left.set(primaryAction ? 485 : 290, Unit.Pixel);
            uninstallButton.setSize(180, 34, false);
            uninstallButton.setBackgroundColor(UITheme.color("button.action.background", 0x7A3018E8));
            uninstallButton.setHoverBackgroundColor(UITheme.color("button.action.hoverBackground", 0xA84722FF));
            uninstallButton.setBorder(1);
            uninstallButton.setBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
            uninstallButton.setHoverBorderColor(UITheme.color("text.accent", 0xF2C766FF));
            panel.addChild(uninstallButton);
        }

        UILabel checkedAt = new UILabel(t().get("tc.plugin.update.last.checked", uiPlayer)
                .replace("PH_CHECKED_AT", result == null || result.checkedAtEpochMillis() <= 0 ? "-"
                        : DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.systemDefault())
                                .format(Instant.ofEpochMilli(result.checkedAtEpochMillis()))));
        checkedAt.setPivot(Pivot.LowerRight);
        checkedAt.setPosition(95, 94, true);
        checkedAt.setSize(300, 24, false);
        checkedAt.setFontSize(12);
        checkedAt.setFontColor(UITheme.color("text.muted", 0xC8C0B2FF));
        checkedAt.setTextAlign(TextAnchor.MiddleRight);
        panel.addChild(checkedAt);
        return panel;
    }

    private List<String> categoryLabels(Category selectedCategory) {
        Set<String> ozPlugins = PluginUpdateService.ozCatalogPluginNames();
        if (selectedCategory == Category.OZ) return List.copyOf(ozPlugins);
        Set<String> labels = new LinkedHashSet<>(PluginUpdateService.externalCatalogPluginNames());
        Set<String> installed = new TreeSet<>(installedPlugins().keySet());
        installed.removeAll(ozPlugins);
        labels.addAll(installed);
        return List.copyOf(labels);
    }

    private String formatVersion(String pluginLabel) {
        String pluginVersion = null;
        PlayerPluginSettings pps = playerPluginSettings.get(pluginLabel);
        if (pps != null) {
            pluginVersion = pps.pluginVersion;
        } else {
            PlayerPluginData ppd = playerPluginData.get(pluginLabel);
            if (ppd != null) {
                pluginVersion = ppd.pluginVersion;
            } else {
                PlayerPluginAdminSettings ppas = playerPluginAdminSettings.get(pluginLabel);
                if (ppas != null) {
                    pluginVersion = ppas.pluginVersion;
                }
            }
        }
        if (pluginVersion == null || pluginVersion.isBlank()) {
            PluginUpdateService.InstalledPlugin installed = installedPlugin(pluginLabel);
            if (installed != null && !installed.version().isBlank()) return "v" + installed.version();
            PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
            return result != null && result.state() == PluginUpdateService.State.NOT_INSTALLED ? "N/A" : "";
        }
        return "v" + pluginVersion;
    }

    private int versionColor(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        if (result == null) return UITheme.color("text.accent", 0xF2C766FF);
        if (result.state() == PluginUpdateService.State.CURRENT) return UITheme.color("status.current", 0x4FC36AFF);
        if (result.state() == PluginUpdateService.State.UPDATE_AVAILABLE) return UITheme.color("status.update", 0xE05252FF);
        return UITheme.color("text.accent", 0xF2C766FF);
    }

    private boolean updateAvailable(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        return result != null && result.state() == PluginUpdateService.State.UPDATE_AVAILABLE;
    }

    private boolean installAvailable(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        return result != null && result.state() == PluginUpdateService.State.NOT_INSTALLED;
    }

    private boolean installing(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        return result != null && result.state() == PluginUpdateService.State.INSTALLING;
    }

    private boolean reinstallAvailable(String pluginLabel) {
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
        return result != null && result.state() == PluginUpdateService.State.CURRENT && compatibleInstalledPlugin(pluginLabel);
    }

    private boolean uninstallAvailable(String pluginLabel) {
        return compatibleInstalledPlugin(pluginLabel) && !installing(pluginLabel);
    }

    private boolean compatibleInstalledPlugin(String pluginLabel) {
        PluginUpdateService.InstalledPlugin plugin = installedPlugin(pluginLabel);
        return plugin != null && (PluginUpdateService.isExternalCatalogPlugin(pluginLabel)
                || plugin.hasGitHubReleaseWebsite());
    }

    private boolean canShowReleaseNotesTab(String pluginLabel) {
        if (!uiPlayer.isAdmin() || pluginLabel == null) return false;
        if (!isExternalPlugin(pluginLabel) || PluginUpdateService.isExternalCatalogPlugin(pluginLabel)) return true;
        PluginUpdateService.InstalledPlugin plugin = installedPlugin(pluginLabel);
        return plugin != null && plugin.hasGitHubReleaseWebsite();
    }

    private java.util.Map<String, PluginUpdateService.InstalledPlugin> installedPlugins() {
        Set<String> registered = new java.util.HashSet<>();
        registered.addAll(playerPluginSettings.keySet());
        registered.addAll(playerPluginData.keySet());
        registered.addAll(playerPluginAdminSettings.keySet());
        PluginUpdateService service = OZTools.pluginUpdateService();
        return service == null ? java.util.Map.of() : service.installedPlugins(registered);
    }

    private PluginUpdateService.InstalledPlugin installedPlugin(String pluginLabel) {
        return installedPlugins().get(pluginLabel);
    }

    private boolean isExternalPlugin(String pluginLabel) {
        return pluginLabel != null && !PluginUpdateService.ozCatalogPluginNames().contains(pluginLabel);
    }

    private boolean isExternalOnly(String pluginLabel) {
        return isExternalPlugin(pluginLabel) && !playerPluginSettings.containsKey(pluginLabel)
                && !playerPluginData.containsKey(pluginLabel) && !playerPluginAdminSettings.containsKey(pluginLabel);
    }

    private boolean showWindowsInstallationWarning() {
        if (PluginUpdateService.isInstallationSupported(true)) return false;
        uiPlayer.showWarningMessageBox(t().get("tc.plugin.update.windows.title", uiPlayer),
                t().get("tc.plugin.update.windows.message", uiPlayer));
        return true;
    }

    private void showUpdateConfirmation() {
        if (!uiPlayer.isAdmin() || (!updateAvailable(selectedPlugin) && !installAvailable(selectedPlugin))) return;
        if (!installAvailable(selectedPlugin) && showWindowsInstallationWarning()) return;
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(selectedPlugin);
        boolean install = installAvailable(selectedPlugin);
        OZUIElement dialog = new OZUIElement();
        dialog.setPivot(Pivot.MiddleCenter);
        dialog.setPosition(50, 50, true);
        dialog.setSize(420, 210, false);
        dialog.setBackgroundColor(UITheme.color("dialog.background", 0x10100EF8));
        dialog.setBorder(1);
        dialog.setBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        addChild(dialog);

        UILabel title = new UILabel(t().get(install ? "tc.plugin.install.title" : "tc.plugin.update.install.title", uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(380, 28, false);
        title.setFontSize(18);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        dialog.addChild(title);
        UILabel message = new UILabel(t().get(install ? "tc.plugin.install.message" : "tc.plugin.update.install.message", uiPlayer)
                .replace("PH_PLUGIN_NAME", selectedPlugin).replace("PH_INSTALLED_VERSION", result.installedVersion())
                .replace("PH_LATEST_VERSION", result.latestVersion()));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 58, false);
        message.setSize(380, 68, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(UITheme.color("text.secondaryLight", 0xE0D8C8FF));
        dialog.addChild(message);
        AdvancedButton cancel = AdvancedButtonFactory.cancel(t().get("tc.btn.cancel", uiPlayer), event -> removeChild(dialog));
        cancel.setPivot(Pivot.UpperLeft);
        cancel.setPosition(24, 154, false);
        cancel.setSize(140, 32, false);
        dialog.addChild(cancel);
        AdvancedButton confirm = AdvancedButtonFactory.danger(t().get(
                install ? "tc.plugin.update.install.action" : "tc.plugin.update.install.confirm", uiPlayer), event -> {
            removeChild(dialog);
            OZTools.installPluginUpdate(selectedPlugin, uiPlayer, this::updateUI);
        });
        confirm.setPivot(Pivot.UpperRight);
        confirm.setPosition(396, 154, false);
        confirm.setSize(170, 32, false);
        dialog.addChild(confirm);
    }

    private void showReinstallConfirmation() {
        if (!uiPlayer.isAdmin() || !reinstallAvailable(selectedPlugin) || showWindowsInstallationWarning()) return;
        PluginUpdateService.Result result = OZTools.pluginUpdateResult(selectedPlugin);
        OZUIElement dialog = confirmationDialog("tc.plugin.update.reinstall.title", "tc.plugin.update.reinstall.message", result);
        AdvancedButton confirm = AdvancedButtonFactory.danger(t().get("tc.plugin.update.reinstall.confirm", uiPlayer), event -> {
            removeChild(dialog);
            OZTools.reinstallPlugin(selectedPlugin, uiPlayer, this::updateUI);
        });
        confirm.setPivot(Pivot.UpperRight);
        confirm.setPosition(396, 154, false);
        confirm.setSize(170, 32, false);
        dialog.addChild(confirm);
    }

    private void showUninstallConfirmation() {
        if (!uiPlayer.isAdmin() || !uninstallAvailable(selectedPlugin) || showWindowsInstallationWarning()) return;
        OZUIElement dialog = confirmationDialog("tc.plugin.update.uninstall.title", "tc.plugin.update.uninstall.message",
                OZTools.pluginUpdateResult(selectedPlugin));
        AdvancedButton confirm = AdvancedButtonFactory.danger(t().get("tc.plugin.update.uninstall.confirm", uiPlayer), event -> {
            removeChild(dialog);
            OZTools.uninstallPlugin(selectedPlugin, uiPlayer, this::updateUI);
        });
        confirm.setPivot(Pivot.UpperRight);
        confirm.setPosition(396, 154, false);
        confirm.setSize(170, 32, false);
        dialog.addChild(confirm);
    }

    private OZUIElement confirmationDialog(String titleKey, String messageKey, PluginUpdateService.Result result) {
        OZUIElement dialog = new OZUIElement();
        dialog.setPivot(Pivot.MiddleCenter);
        dialog.setPosition(50, 50, true);
        dialog.setSize(420, 210, false);
        dialog.setBackgroundColor(UITheme.color("dialog.background", 0x10100EF8));
        dialog.setBorder(1);
        dialog.setBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        addChild(dialog);
        UILabel title = new UILabel(t().get(titleKey, uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(380, 28, false);
        title.setFontSize(18);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        dialog.addChild(title);
        UILabel message = new UILabel(t().get(messageKey, uiPlayer).replace("PH_PLUGIN_NAME", selectedPlugin)
                .replace("PH_LATEST_VERSION", result == null ? "?" : result.latestVersion()));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 58, false);
        message.setSize(380, 68, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(UITheme.color("text.secondaryLight", 0xE0D8C8FF));
        dialog.addChild(message);
        AdvancedButton cancel = AdvancedButtonFactory.cancel(t().get("tc.btn.cancel", uiPlayer), event -> removeChild(dialog));
        cancel.setPivot(Pivot.UpperLeft);
        cancel.setPosition(24, 154, false);
        cancel.setSize(140, 32, false);
        dialog.addChild(cancel);
        return dialog;
    }

    private List<String> pendingUpdates() {
        List<String> pending = new ArrayList<>();
        for (Category group : Category.values()) {
            for (String pluginLabel : categoryLabels(group)) {
                if (updateAvailable(pluginLabel)) pending.add(pluginLabel);
            }
        }
        return pending;
    }

    private void showAllUpdatesConfirmation(List<String> pluginLabels) {
        if (!uiPlayer.isAdmin() || pluginLabels == null || pluginLabels.size() < 2) return;
        if (showWindowsInstallationWarning()) return;
        OZUIElement dialog = new OZUIElement();
        dialog.setPivot(Pivot.MiddleCenter);
        dialog.setPosition(50, 50, true);
        dialog.setSize(560, 370, false);
        dialog.setBackgroundColor(UITheme.color("dialog.background", 0x10100EF8));
        dialog.setBorder(1);
        dialog.setBorderColor(UITheme.color("navigation.activeBorder", 0xD7AE55FF));
        addChild(dialog);

        UILabel title = new UILabel(t().get("tc.plugin.update.all.title", uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(520, 28, false);
        title.setFontSize(18);
        title.setFontColor(UITheme.color("text.primary", 0xF4F0E6FF));
        dialog.addChild(title);

        UILabel message = new UILabel(t().get("tc.plugin.update.all.message", uiPlayer)
                .replace("PH_PLUGIN_COUNT", String.valueOf(pluginLabels.size())));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 50, false);
        message.setSize(520, 34, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(UITheme.color("text.secondaryLight", 0xE0D8C8FF));
        dialog.addChild(message);

        UIScrollView notes = new UIScrollView(ScrollViewMode.Vertical);
        notes.setPivot(Pivot.UpperLeft);
        notes.setPosition(20, 92, false);
        notes.setSize(520, 208, false);
        StringBuilder text = new StringBuilder();
        for (String pluginLabel : pluginLabels) {
            PluginUpdateService.Result result = OZTools.pluginUpdateResult(pluginLabel);
            text.append(pluginLabel).append(" — ")
                    .append(result == null ? "" : "v" + result.installedVersion() + " → v" + result.latestVersion())
                    .append("\n");
            if (result != null && !result.releaseNotes().isBlank()) text.append(result.releaseNotes()).append("\n");
            text.append("\n");
        }
        String releaseNotes = text.toString().trim();
        UILabel noteText = new UILabel(releaseNotes);
        noteText.setPivot(Pivot.UpperLeft);
        noteText.setPosition(0, 0, false);
        noteText.style.width.set(100, Unit.Percent);
        int visualLines = Math.max(1, releaseNotes.split("\\R", -1).length + (releaseNotes.length() / 62));
        noteText.style.height.set(Math.max(208, visualLines * 16 + 20), Unit.Pixel);
        noteText.setFontSize(12);
        noteText.setTextWrap(true);
        noteText.setFontColor(UITheme.color("text.secondaryLight", 0xE0D8C8FF));
        notes.addChild(noteText);
        dialog.addChild(notes);

        AdvancedButton cancel = AdvancedButtonFactory.cancel(t().get("tc.btn.cancel", uiPlayer), event -> removeChild(dialog));
        cancel.setPivot(Pivot.UpperLeft);
        cancel.setPosition(24, 322, false);
        cancel.setSize(150, 32, false);
        dialog.addChild(cancel);
        AdvancedButton confirm = AdvancedButtonFactory.danger(t().get("tc.plugin.update.all.action", uiPlayer), event -> {
            removeChild(dialog);
            OZTools.installPluginUpdates(pluginLabels, uiPlayer, this::updateUI);
        });
        confirm.setPivot(Pivot.UpperRight);
        confirm.setPosition(536, 322, false);
        confirm.setSize(190, 32, false);
        dialog.addChild(confirm);
    }

    private boolean canShowPluginSettingsTab(String pluginLabel) {
        return uiPlayer.isAdmin() && pluginLabel != null && playerPluginAdminSettings.containsKey(pluginLabel);
    }
}
