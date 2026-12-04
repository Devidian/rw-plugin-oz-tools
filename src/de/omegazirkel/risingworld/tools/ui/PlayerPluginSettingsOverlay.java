package de.omegazirkel.risingworld.tools.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.PluginSettings;
import de.omegazirkel.risingworld.tools.PluginUpdateService;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import net.risingworld.api.Server;
import net.risingworld.api.objects.Player;
import net.risingworld.api.ui.UIElement;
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

    private UIElement navSidebar;
    private UIScrollView navList;
    private UIElement tabBar;
    private UIElement content;
    private PluginUiRegistry.Entry<?> displayedEntry;

    private String selectedPlugin;
    private String selectedTab = TAB_SETTINGS;

    public PlayerPluginSettingsOverlay(Player uiPlayer) {
        super(uiPlayer);

        // Main container
        UIElement containerPanel = new UIElement();
        containerPanel.setPivot(Pivot.MiddleCenter);
        containerPanel.setSize(80, 78, true);
        containerPanel.setPosition(50, 50, true);
        containerPanel.setBackgroundColor(0x10100EE8);
        containerPanel.setBorderColor(0xB8913CFF);
        containerPanel.setBorder(1);
        this.addChild(containerPanel);

        // navigation bar
        this.navSidebar = new UIElement();
        this.navSidebar.setPivot(Pivot.UpperLeft);
        this.navSidebar.setSize(22, 100, true);
        this.navSidebar.style.paddingTop.set(8);
        this.navSidebar.style.paddingLeft.set(8);
        this.navSidebar.style.paddingRight.set(8);
        this.navSidebar.style.borderRightWidth.set(1);
        this.navSidebar.style.borderRightColor.set(0x8A6A2DFF);
        containerPanel.addChild(this.navSidebar);

        this.navList = new UIScrollView(ScrollViewMode.Vertical);
        this.navList.setPivot(Pivot.UpperLeft);
        this.navList.style.position.set(Position.Absolute);
        this.navList.setSize(100, 86, true);
        this.navList.style.maxHeight.set(660, Unit.Pixel);
        this.navSidebar.addChild(this.navList);

        // content panel
        UIElement contentPanel = new UIElement();
        contentPanel.setPivot(Pivot.UpperLeft);
        contentPanel.setPosition(22, 0, true);
        contentPanel.setSize(78, 100, true);
        containerPanel.addChild(contentPanel);

        this.tabBar = new UIElement();
        this.tabBar.setPivot(Pivot.UpperLeft);
        this.tabBar.style.left.set(4, Unit.Percent);
        this.tabBar.style.top.set(8, Unit.Pixel);
        this.tabBar.style.width.set(92, Unit.Percent);
        this.tabBar.style.height.set(42, Unit.Pixel);
        contentPanel.addChild(this.tabBar);

        this.content = new UIElement();
        this.content.setPivot(Pivot.UpperLeft);
        this.content.style.top.set(50, Unit.Pixel);
        this.content.setSize(100, 92, true);
        contentPanel.addChild(this.content);

        selectedPlugin = firstPluginLabel();
        updateUI();
    }

    public void updateUI() {
        // 1. clear navigation bar
        navSidebar.removeAllChilds();
        navList.removeAllChilds();
        navSidebar.addChild(navList);
        tabBar.removeAllChilds();
        if (selectedPlugin == null || !pluginLabels().contains(selectedPlugin)) {
            selectedPlugin = firstPluginLabel();
        }
        if (TAB_PLUGIN_SETTINGS.equals(selectedTab) && !canShowPluginSettingsTab(selectedPlugin)) {
            selectedTab = TAB_SETTINGS;
        }
        if (TAB_EXTERNAL_DATA.equals(selectedTab) && !OZTools.name.equals(selectedPlugin)) {
            selectedTab = TAB_SETTINGS;
        }
        if (TAB_RELEASE_NOTES.equals(selectedTab) && !canShowReleaseNotesTab(selectedPlugin)) selectedTab = TAB_SETTINGS;
        if (TAB_EXTERNAL_NOTES.equals(selectedTab) && !isExternalPlugin(selectedPlugin)) selectedTab = TAB_SETTINGS;
        if (isExternalPlugin(selectedPlugin) && (TAB_SETTINGS.equals(selectedTab) || TAB_DATA.equals(selectedTab)
                || TAB_PLUGIN_SETTINGS.equals(selectedTab))) selectedTab = TAB_EXTERNAL_NOTES;
        // fill navigation bar for every playerPluginSettings
        int navIndex = 0;
        for (String pluginLabel : pluginLabels()) {
            AdvancedButton navButton = AdvancedButtonFactory.custom(new AdvancedButtonState(
                    AdvancedBaseButton.State.DEFAULT,
                    pluginLabel.equals(selectedPlugin) ? 0xD7AE55FF : 0x5E4A25FF,
                    pluginLabel.equals(selectedPlugin) ? 0x3A2D18D8 : 0x181713C8,
                    0xF4F0E6FF, 0xD7AE55FF, 0x2A2419E8, "", null));
            navButton.setPivot(Pivot.UpperLeft);
            navButton.setPosition(0, navIndex++ * 44, false);
            navButton.style.width.set(96, Unit.Percent);
            navButton.style.height.set(38, Unit.Pixel);
            navButton.setBackgroundColor(pluginLabel.equals(selectedPlugin) ? 0x3A2D18D8 : 0x181713C8);
            navButton.setHoverBackgroundColor(0x2A2419E8);
            navButton.setPadding(8);
            navButton.style.marginTop.set(3);
            navButton.style.marginBottom.set(3);
            navButton.setBorder(1);
            navButton.setBorderColor(pluginLabel.equals(selectedPlugin) ? 0xD7AE55FF : 0x5E4A25FF);
            navButton.setHoverBorderColor(0xD7AE55FF);
            navButton.style.borderBottomWidth.set(1);
            navButton.style.borderBottomColor.set(0x5E4A25FF);
            UILabel btnLabel = new UILabel(pluginLabel);
            btnLabel.setPivot(Pivot.MiddleLeft);
            btnLabel.setPosition(8, 50, true);
            btnLabel.setSize(60, 24, true);
            btnLabel.setFontSize(13);
            btnLabel.setFontColor(0xF4F0E6FF);
            btnLabel.setTextAlign(TextAnchor.MiddleLeft);
            UILabel versionLabel = new UILabel(formatVersion(pluginLabel));
            versionLabel.setPivot(Pivot.MiddleRight);
            versionLabel.setPosition(96, 50, true);
            versionLabel.setSize(32, 22, true);
            versionLabel.setFontSize(12);
            versionLabel.setFontColor(versionColor(pluginLabel));
            versionLabel.setTextAlign(TextAnchor.MiddleRight);
            navButton.setClickAction(event -> {
                selectedPlugin = pluginLabel;
                if (isExternalPlugin(pluginLabel)) {
                    selectedTab = TAB_EXTERNAL_NOTES;
                } else if (!playerPluginSettings.containsKey(pluginLabel) && canShowReleaseNotesTab(pluginLabel)) {
                    selectedTab = TAB_RELEASE_NOTES;
                }
                updateUI();
            });
            navButton.addChild(btnLabel);
            navButton.addChild(versionLabel);
            navList.addChild(navButton);
        }
        if (uiPlayer.isAdmin()) {
            List<String> pendingUpdates = pendingUpdates();
            if (pendingUpdates.size() >= 2) {
                AdvancedButton updateAllButton = AdvancedButtonFactory.danger(t().get("tc.plugin.update.all.action", uiPlayer), event ->
                        showAllUpdatesConfirmation(pendingUpdates));
                updateAllButton.setPivot(Pivot.LowerLeft);
                updateAllButton.style.position.set(Position.Absolute);
                updateAllButton.style.left.set(0, Unit.Pixel);
                updateAllButton.style.width.set(100, Unit.Percent);
                updateAllButton.style.height.set(38, Unit.Pixel);
                updateAllButton.setPosition(0, 91.2f, true);
                updateAllButton.setBackgroundColor(0x7A3018E8);
                updateAllButton.setHoverBackgroundColor(0xA84722FF);
                updateAllButton.setBorder(1);
                updateAllButton.setBorderColor(0xD7AE55FF);
                updateAllButton.setHoverBorderColor(0xF2C766FF);
                navSidebar.addChild(updateAllButton);
            }
            AdvancedButton checkUpdatesButton = AdvancedButtonFactory.defaultButton(t().get("tc.plugin.update.check.action", uiPlayer),
                    event -> OZTools.checkPluginUpdates(uiPlayer, this::updateUI));
            checkUpdatesButton.setPivot(Pivot.LowerLeft);
            checkUpdatesButton.style.position.set(Position.Absolute);
            checkUpdatesButton.style.left.set(0, Unit.Pixel);
            checkUpdatesButton.style.width.set(100, Unit.Percent);
            checkUpdatesButton.style.height.set(38, Unit.Pixel);
            // Relative vertical positions keep the footer usable even though this
            // UI implementation ignores CSS bottom offsets for overlay children.
            checkUpdatesButton.setPosition(0, 95.7f, true);
            checkUpdatesButton.setBackgroundColor(0x201B13D8);
            checkUpdatesButton.setHoverBackgroundColor(0x342915E8);
            checkUpdatesButton.setBorder(1);
            checkUpdatesButton.setBorderColor(0x8A6A2DFF);
            checkUpdatesButton.setHoverBorderColor(0xD7AE55FF);
            navSidebar.addChild(checkUpdatesButton);
        }
        // add close button at the bottom
        AdvancedButton closeButton = AdvancedButtonFactory.defaultButton("", event -> close());
        closeButton.setPivot(Pivot.LowerLeft);
        closeButton.style.position.set(Position.Absolute);
        closeButton.style.left.set(0, Unit.Pixel);
        closeButton.style.width.set(100, Unit.Percent);
        closeButton.style.height.set(38, Unit.Pixel);
        closeButton.setPosition(0, 100, true);
        closeButton.setBackgroundColor(0x201B13D8);
        closeButton.setHoverBackgroundColor(0x342915E8);
        closeButton.setBorder(1);
        closeButton.setBorderColor(0x8A6A2DFF);
        closeButton.setHoverBorderColor(0xD7AE55FF);
        String closeText = t().get("tc.btn.close", uiPlayer);
        closeButton.setTextTooltip(closeText);
        UILabel btnLabel = new UILabel(closeText);
        btnLabel.setPivot(Pivot.MiddleCenter);
        btnLabel.setPosition(50, 50, true);
        btnLabel.setFontColor(0xF4F0E6FF);
        btnLabel.setTextAlign(TextAnchor.MiddleCenter);
        closeButton.addChild(btnLabel);
        navSidebar.addChild(closeButton);

        int tabPosition = 0;
        if (isExternalPlugin(selectedPlugin)) {
            addTabButton(TAB_EXTERNAL_NOTES, t().get("tc.tab.external.notes", uiPlayer), tabPosition);
            tabPosition += 150;
        } else {
            addTabButton(TAB_SETTINGS, t().get("tc.tab.settings", uiPlayer), tabPosition);
            tabPosition += 150;
            addTabButton(TAB_DATA, t().get("tc.tab.data", uiPlayer), tabPosition);
            tabPosition += 150;
        }
        if (canShowReleaseNotesTab(selectedPlugin)) {
            addTabButton(TAB_RELEASE_NOTES, t().get("tc.tab.release.notes", uiPlayer), tabPosition);
            tabPosition += 150;
        }
        if (canShowPluginSettingsTab(selectedPlugin)) {
            addTabButton(TAB_PLUGIN_SETTINGS, t().get("tc.tab.plugin.settings", uiPlayer), tabPosition);
            tabPosition += 150;
        }
        if (OZTools.name.equals(selectedPlugin)) {
            addTabButton(TAB_EXTERNAL_DATA, t().get("tc.tab.external.data", uiPlayer), tabPosition, 195);
        }

        // clear content
        content.removeAllChilds();
        displayedEntry = null;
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

    public void close() {
        uiPlayer.removeUIElement(this);
        uiPlayer.closeAllActiveUIWindows();
        uiPlayer.deleteAttribute("tools.ui.overlay");
    }

    private void addTabButton(String tab, String label, int x) {
        addTabButton(tab, label, x, 140);
    }

    private void addTabButton(String tab, String label, int x, int width) {
        boolean active = tab.equals(selectedTab);
        AdvancedButton tabButton = AdvancedButtonFactory.custom(new AdvancedButtonState(
                AdvancedBaseButton.State.DEFAULT, active ? 0xD7AE55FF : 0x5E4A25FF,
                active ? 0x3A2D18D8 : 0x181713C8, active ? 0xF2C766FF : 0xF4F0E6FF,
                0xD7AE55FF, 0x2A2419E8, "", event -> {
                    selectedTab = tab;
                    updateUI();
                }));
        tabButton.setPivot(Pivot.UpperLeft);
        tabButton.setPosition(x, 0, false);
        tabButton.setSize(width, 34, false);
        tabButton.setBackgroundColor(active ? 0x3A2D18D8 : 0x181713C8);
        tabButton.setHoverBackgroundColor(0x2A2419E8);
        tabButton.setBorder(1);
        tabButton.setBorderColor(active ? 0xD7AE55FF : 0x5E4A25FF);
        tabButton.setHoverBorderColor(0xD7AE55FF);
        UILabel tabLabel = new UILabel(label);
        tabLabel.setPivot(Pivot.MiddleCenter);
        tabLabel.setPosition(50, 50, true);
        tabLabel.setFontSize(width > 140 ? 12 : 13);
        tabLabel.setFontColor(active ? 0xF2C766FF : 0xF4F0E6FF);
        tabLabel.setTextAlign(TextAnchor.MiddleCenter);
        tabButton.addChild(tabLabel);
        tabBar.addChild(tabButton);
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
        UILabel label = new UILabel(t().get("tc.settings.empty", uiPlayer).replace("PH_PLUGIN_NAME", pluginLabel));
        label.setPivot(Pivot.MiddleCenter);
        label.setPosition(50, 50, true);
        label.setFontSize(16);
        label.setFontColor(0xC8C0B2FF);
        label.setTextAlign(TextAnchor.MiddleCenter);
        return label;
    }

    private UILabel externalNotesContent(String pluginLabel) {
        PluginUpdateService.InstalledPlugin plugin = installedPlugin(pluginLabel);
        String key = plugin != null && plugin.hasGitHubReleaseWebsite()
                ? "tc.plugin.external.github" : "tc.plugin.external.no.github";
        UILabel label = new UILabel(t().get(key, uiPlayer).replace("PH_PLUGIN_NAME", pluginLabel));
        label.setPivot(Pivot.MiddleCenter);
        label.setPosition(50, 50, true);
        label.setSize(86, 48, true);
        label.setFontSize(15);
        label.setTextWrap(true);
        label.setFontColor(0xC8C0B2FF);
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
        title.setFontColor(0xF4F0E6FF);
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
        subtitle.setFontColor(0xC8C0B2FF);
        panel.addChild(subtitle);

        UIScrollView scroll = new UIScrollView(ScrollViewMode.Vertical);
        scroll.setPivot(Pivot.UpperLeft);
        scroll.style.left.set(4, Unit.Percent);
        scroll.style.top.set(50, Unit.Pixel);
        scroll.setSize(92, 68, true);
        scroll.style.borderTopWidth.set(1);
        scroll.style.borderTopColor.set(0x6A5228FF);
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
        notesLabel.setFontColor(0xE0D8C8FF);
        scroll.addChild(notesLabel);

        AdvancedButton checkPlugin = AdvancedButtonFactory.defaultButton(t().get("tc.plugin.update.check.plugin.action", uiPlayer),
                event -> OZTools.checkPluginUpdate(pluginLabel, uiPlayer, this::updateUI));
        checkPlugin.setPivot(Pivot.LowerLeft);
        checkPlugin.setPosition(5, 94, true);
        checkPlugin.setSize(220, 34, false);
        checkPlugin.setBackgroundColor(0x201B13D8);
        checkPlugin.setHoverBackgroundColor(0x342915E8);
        checkPlugin.setBorder(1);
        checkPlugin.setBorderColor(0x8A6A2DFF);
        checkPlugin.setHoverBorderColor(0xD7AE55FF);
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
            updateButton.setBackgroundColor(0x7A3018E8);
            updateButton.setHoverBackgroundColor(0xA84722FF);
            updateButton.setBorder(1);
            updateButton.setBorderColor(0xD7AE55FF);
            updateButton.setHoverBorderColor(0xF2C766FF);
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
            uninstallButton.setBackgroundColor(0x7A3018E8);
            uninstallButton.setHoverBackgroundColor(0xA84722FF);
            uninstallButton.setBorder(1);
            uninstallButton.setBorderColor(0xD7AE55FF);
            uninstallButton.setHoverBorderColor(0xF2C766FF);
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
        checkedAt.setFontColor(0xC8C0B2FF);
        checkedAt.setTextAlign(TextAnchor.MiddleRight);
        panel.addChild(checkedAt);
        return panel;
    }

    private Set<String> pluginLabels() {
        Set<String> labels = new TreeSet<>();
        labels.addAll(playerPluginSettings.keySet());
        labels.addAll(playerPluginData.keySet());
        labels.addAll(playerPluginAdminSettings.keySet());
        labels.addAll(PluginUpdateService.managedPluginNames());
        labels.addAll(installedPlugins().keySet());
        return labels;
    }

    private String firstPluginLabel() {
        Set<String> labels = pluginLabels();
        return labels.isEmpty() ? null : labels.iterator().next();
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
        if (result == null) return 0xF2C766FF;
        if (result.state() == PluginUpdateService.State.CURRENT) return 0x4FC36AFF;
        if (result.state() == PluginUpdateService.State.UPDATE_AVAILABLE) return 0xE05252FF;
        return 0xF2C766FF;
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
        return plugin != null && plugin.hasGitHubReleaseWebsite()
                && (!plugin.external() || PluginSettings.getInstance().allowExternalPluginRepositories);
    }

    private boolean canShowReleaseNotesTab(String pluginLabel) {
        if (!uiPlayer.isAdmin() || pluginLabel == null) return false;
        if (!isExternalPlugin(pluginLabel)) return true;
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
        PluginUpdateService.InstalledPlugin plugin = installedPlugin(pluginLabel);
        return plugin != null && plugin.external();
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
        dialog.setBackgroundColor(0x10100EF8);
        dialog.setBorder(1);
        dialog.setBorderColor(0xD7AE55FF);
        addChild(dialog);

        UILabel title = new UILabel(t().get(install ? "tc.plugin.install.title" : "tc.plugin.update.install.title", uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(380, 28, false);
        title.setFontSize(18);
        title.setFontColor(0xF4F0E6FF);
        dialog.addChild(title);
        UILabel message = new UILabel(t().get(install ? "tc.plugin.install.message" : "tc.plugin.update.install.message", uiPlayer)
                .replace("PH_PLUGIN_NAME", selectedPlugin).replace("PH_INSTALLED_VERSION", result.installedVersion())
                .replace("PH_LATEST_VERSION", result.latestVersion()));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 58, false);
        message.setSize(380, 68, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(0xE0D8C8FF);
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
        dialog.setBackgroundColor(0x10100EF8);
        dialog.setBorder(1);
        dialog.setBorderColor(0xD7AE55FF);
        addChild(dialog);
        UILabel title = new UILabel(t().get(titleKey, uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(380, 28, false);
        title.setFontSize(18);
        title.setFontColor(0xF4F0E6FF);
        dialog.addChild(title);
        UILabel message = new UILabel(t().get(messageKey, uiPlayer).replace("PH_PLUGIN_NAME", selectedPlugin)
                .replace("PH_LATEST_VERSION", result == null ? "?" : result.latestVersion()));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 58, false);
        message.setSize(380, 68, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(0xE0D8C8FF);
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
        for (String pluginLabel : pluginLabels()) {
            if (updateAvailable(pluginLabel)) {
                pending.add(pluginLabel);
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
        dialog.setBackgroundColor(0x10100EF8);
        dialog.setBorder(1);
        dialog.setBorderColor(0xD7AE55FF);
        addChild(dialog);

        UILabel title = new UILabel(t().get("tc.plugin.update.all.title", uiPlayer));
        title.setPivot(Pivot.UpperLeft);
        title.setPosition(20, 18, false);
        title.setSize(520, 28, false);
        title.setFontSize(18);
        title.setFontColor(0xF4F0E6FF);
        dialog.addChild(title);

        UILabel message = new UILabel(t().get("tc.plugin.update.all.message", uiPlayer)
                .replace("PH_PLUGIN_COUNT", String.valueOf(pluginLabels.size())));
        message.setPivot(Pivot.UpperLeft);
        message.setPosition(20, 50, false);
        message.setSize(520, 34, false);
        message.setFontSize(13);
        message.setTextWrap(true);
        message.setFontColor(0xE0D8C8FF);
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
        noteText.setFontColor(0xE0D8C8FF);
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
