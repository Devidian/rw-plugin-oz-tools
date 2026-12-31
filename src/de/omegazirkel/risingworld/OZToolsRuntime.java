
package de.omegazirkel.risingworld;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.Connection;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.sql.SQLException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import de.omegazirkel.risingworld.tools.Colors;
import de.omegazirkel.risingworld.tools.FileChangeListener;
import de.omegazirkel.risingworld.tools.I18n;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.PluginFileWatcher;
import de.omegazirkel.risingworld.tools.PluginReloadDebouncer;
import de.omegazirkel.risingworld.tools.PluginSettings;
import de.omegazirkel.risingworld.tools.PluginUpdateService;
import de.omegazirkel.risingworld.tools.PlayerSettings;
import de.omegazirkel.risingworld.tools.ServerThreadDispatcher;
import de.omegazirkel.risingworld.tools.ThreadDiagnostics;
import de.omegazirkel.risingworld.tools.ToolsPlayerPreferences;
import de.omegazirkel.risingworld.tools.WSClientEndpoint;
import de.omegazirkel.risingworld.tools.GameConnectorService;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import de.omegazirkel.risingworld.tools.db.SQLiteConnectionFactory;
import de.omegazirkel.risingworld.tools.settings.PlayerPluginAdminSettings;
import de.omegazirkel.risingworld.tools.ui.AdminPluginSettingsPanel;
import de.omegazirkel.risingworld.tools.ui.AssetManager;
import de.omegazirkel.risingworld.tools.ui.InventoryOverlayPanel;
import de.omegazirkel.risingworld.tools.ui.InventorySidebar;
import de.omegazirkel.risingworld.tools.ui.ItemInspectorPanel;
import de.omegazirkel.risingworld.tools.ui.PlayerPluginSettingsOverlay;
import de.omegazirkel.risingworld.tools.ui.PluginInfoStatusProviders;
import de.omegazirkel.risingworld.tools.ui.PluginMenuManager;
import de.omegazirkel.risingworld.tools.ui.SharedIndicatorManager;
import de.omegazirkel.risingworld.tools.ui.ToolsPluginInfoStatusProvider;
import de.omegazirkel.risingworld.tools.ui.ToolsPrivacyOverlay;
import de.omegazirkel.risingworld.tools.ui.PluginUpdateActions;
import de.omegazirkel.risingworld.tools.ui.ToolsPlayerPluginData;
import de.omegazirkel.risingworld.tools.ui.ToolsPlayerPluginSettings;
import de.omegazirkel.risingworld.tools.ui.ToolsPlayerPluginSettingsPanel;
import net.risingworld.api.Plugin;
import net.risingworld.api.Server;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerConnectEvent;
import net.risingworld.api.events.general.HttpRequestEvent;
import net.risingworld.api.events.player.PlayerDisconnectEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;
import net.risingworld.api.events.player.ui.PlayerToggleInventoryEvent;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.objects.Player;

/**
 *
 * @author Maik 'Devidian' Laschober
 */
class OZToolsRuntime extends Plugin {
    private static final String LOGGER_NAME = "OZ.Tools";
    static final String pluginCMD = "ozt";
    private PluginFileWatcher fileWatcher;
    private PluginReloadDebouncer debouncer;
    private ServerThreadDispatcher serverThreadDispatcher;
    private ThreadDiagnostics threadDiagnostics;
    private PluginUpdateService pluginUpdateService;
    private PluginUpdateActions pluginUpdateActions;
    private Runnable removeMapSetup = () -> {};
    private volatile GameConnectorService gameConnectorService;
    private static volatile PluginUpdateService activePluginUpdateService;
    private static volatile OZToolsRuntime activeTools;

    private void reloadPluginsAfterClosingWindows() {
        if (activeTools != this) return;
        for (Player player : Server.getAllPlayers()) {
            if (player != null && player.isConnected()) {
                InventoryOverlayPanel.remove(player);
                InventoryOverlayPanel.removeMenu(player);
                PlayerPluginSettingsOverlay.detachManager(player);
                InventorySidebar.hide(player);
                ItemInspectorPanel.clear(player);
                player.hideInventory();
                player.closeAllActiveUIWindows();
            }
        }
        executeDelayed(0.2f, () -> {
            if (activeTools == this) Server.sendInputCommand("reloadplugins");
        });
    }

    static void runAfterModalClose(Player player, Runnable action) {
        OZToolsRuntime tools = activeTools;
        if (tools == null || player == null || action == null) return;
        // The client applies closeAllActiveUIWindows asynchronously. Open the
        // selected plugin UI after that close has reached the client.
        tools.executeDelayed(0.2f, () -> {
            if (activeTools == tools && player.isConnected()) action.run();
        });
    }

    static void dispatchPluginUiChange(Runnable action) {
        OZToolsRuntime tools = activeTools;
        if (tools != null && tools.serverThreadDispatcher != null) {
            tools.serverThreadDispatcher.dispatch(() -> {
                if (activeTools == tools) action.run();
            });
        }
    }

    private static final Set<GameConnectorFeatureRegistration> connectorFeatureRegistrations = ConcurrentHashMap.newKeySet();

    private static final class GameConnectorFeatureRegistration implements AutoCloseable {
        private final Function<OZToolsRuntime, AutoCloseable> register;
        private volatile AutoCloseable delegate = () -> { };

        private GameConnectorFeatureRegistration(Function<OZToolsRuntime, AutoCloseable> register) {
            this.register = register;
        }

        private synchronized void bind(OZToolsRuntime runtime) {
            if (!connectorFeatureRegistrations.contains(this)) return;
            try {
                delegate.close();
            } catch (Exception ignored) {
                // The old connector may already have been stopped during settings reload.
            }
            delegate = register.apply(runtime);
        }

        @Override
        public synchronized void close() {
            connectorFeatureRegistrations.remove(this);
            try {
                delegate.close();
            } catch (Exception ignored) {
                // Closing a feature declaration is best effort during plugin unload.
            }
        }
    }

    public static void checkPluginUpdates() {
        PluginUpdateService service = activePluginUpdateService;
        if (service != null) service.checkAsync();
    }

    public static void checkPluginUpdates(Player player) {
        checkPluginUpdates(player, null);
    }

    public static void checkPluginUpdates(Player player, Runnable onCompleted) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.checkPluginUpdates(player, onCompleted);
    }

    public static void refreshPluginCatalog(Player player, Runnable onCompleted) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.refreshPluginCatalog(player, onCompleted);
    }

    public static void checkPluginUpdate(String pluginName, Player player, Runnable onCompleted) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.checkPluginUpdate(pluginName, player, onCompleted);
    }

    private static PluginUpdateActions updateActions() {
        OZToolsRuntime runtime = activeTools;
        return runtime == null ? null : runtime.pluginUpdateActions;
    }

    public static PluginUpdateService.Result pluginUpdateResult(String pluginName) {
        PluginUpdateService service = activePluginUpdateService;
        return service == null ? null : service.results().get(pluginName);
    }

    public static PluginUpdateService pluginUpdateService() { return activePluginUpdateService; }

    /** Resolves the configured player language for all OZ plugin translations. */
    public static String getPlayerLanguage(Player player) {
        return ToolsPlayerPreferences.language(player);
    }

    public static void installPluginUpdate(String pluginName, Player player, Runnable onStateChanged) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.installPluginUpdate(pluginName, player, onStateChanged);
    }

    public static void reinstallPlugin(String pluginName, Player player, Runnable onStateChanged) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.reinstallPlugin(pluginName, player, onStateChanged);
    }

    public static void uninstallPlugin(String pluginName, Player player, Runnable onStateChanged) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.uninstallPlugin(pluginName, player, onStateChanged);
    }

    public static void installPluginUpdates(List<String> pluginNames, Player player, Runnable onStateChanged) {
        PluginUpdateActions actions = updateActions();
        if (actions != null) actions.installPluginUpdates(pluginNames, player, onStateChanged);
    }

    private static final AtomicBoolean shutdownHookRegistered = new AtomicBoolean(false);

    public static OZLogger logger() {
        return OZLogger.getInstance(LOGGER_NAME);
    }

    private static PluginSettings s = null;
    private static I18n t = null;
    private static Connection sqliteCon;
    private de.omegazirkel.risingworld.tools.privacy.PlayerErasureService playerErasureService;
    private de.omegazirkel.risingworld.tools.privacy.PlayerErasureService.Registration managerErasureRegistration;
    private AutoCloseable managerErasureFeature;
    private static PlayerSettings playerSettings;
    private final static Colors c = Colors.getInstance();
    public static String name = null;

    /**
     *
     */
    @Override
    public void onEnable() {
        OZLogger.resetShutdownMode();
        // for loading correct I18n in other classes
        name = this.getDescription("name");
        s = PluginSettings.getInstance((OZTools) this);
        s.initSettings();
        de.omegazirkel.risingworld.tools.ui.theme.UITheme.initialize(Path.of(getPath()), s.uiTheme);
        configureThreadDiagnostics();
        t = I18n.getInstance(this);
        AssetManager.loadDefaultIcons((OZTools) this);
        try {
            sqliteCon = SQLiteConnectionFactory.open(this);
            playerSettings = new PlayerSettings(sqliteCon);
        } catch (RuntimeException ex) {
            logger().error("Failed to initialize Tools player settings database: " + ex.getMessage());
        }
        if (playerSettings != null) {
            try {
                playerErasureService = new de.omegazirkel.risingworld.tools.privacy.PlayerErasureService(
                        (OZTools) this, t, playerSettings);
            } catch (SQLException | RuntimeException ex) {
                logger().error("Failed to initialize player erasure journal: " + ex.getMessage());
            }
        }

        serverThreadDispatcher = new ServerThreadDispatcher(this);
        SharedIndicatorManager.start(this::isMainThread, serverThreadDispatcher::dispatch);
        pluginUpdateService = new PluginUpdateService((OZTools) this, sqliteCon);
        pluginUpdateActions = new PluginUpdateActions(pluginUpdateService, serverThreadDispatcher, t,
                () -> executeDelayed(5, this::reloadPluginsAfterClosingWindows));
        activePluginUpdateService = pluginUpdateService;
        activeTools = this;
        removeMapSetup = de.omegazirkel.risingworld.tools.bridge.MapSetupBridge.register("tools",
                () -> java.util.Map.of("version", getDescription("version"),
                        "routes", Boolean.toString(s.webAllowRoutes),
                        "connector", Boolean.toString(s.webUseWebsockets),
                        "serverRoutes", Boolean.toString(gameConnectorService != null && gameConnectorService.pluginRoutesConfigured()),
                        "offer", gameConnectorService == null ? "" : gameConnectorService.mapOffer(),
                        "status", gameConnectorService == null ? "offline" : gameConnectorService.mapStatus()),
                (player, action) -> {
                    if (!player.isAdmin()) return false;
                    Path path = s.enableMapAccess(action);
                    if (path == null) return false;
                    onSettingsChanged(path);
                    return switch (action) {
                        case ROUTES -> s.webAllowRoutes;
                        case CONNECTOR -> s.webUseWebsockets;
                        default -> false;
                    };
                });
        gameConnectorService = new GameConnectorService((OZTools) this, s, serverThreadDispatcher);
        rebindGameConnectorFeatures();
        gameConnectorService.start();
        managerErasureFeature = registerGameConnectorFeature("playerErasure");
        managerErasureRegistration = de.omegazirkel.risingworld.tools.privacy.PlayerErasureService.register(
                "manager", ignored -> gameConnectorService != null && gameConnectorService.erasureReady(), request -> {
                    String uid = Server.getPlayerUID(request.playerDbId());
                    return uid != null && !uid.isBlank() && gameConnectorService != null
                            && gameConnectorService.erasePlayer(request.id(), request.playerDbId(), uid);
                });
        if (s.automaticPluginUpdateCheck) {
            executeDelayed(Math.max(1, s.pluginUpdateCheckDelaySeconds), pluginUpdateService::checkAsync);
        }

        // Register the shutdown hook only once for the entire lifetime of the JVM.
        if (shutdownHookRegistered.compareAndSet(false, true)) {
            Runtime.getRuntime().addShutdownHook(new Thread(OZLogger::terminate, "OZ-Log4j-Terminator"));
            logger().info("JVM shutdown hook for Log4j termination registered.");
        }

        // Debounce: reload all plugins after 10 seconds from the last jar change
        debouncer = new PluginReloadDebouncer(() -> {
            if (!s.reloadOnChange) {
                logger().warn("⚠️ jar changed but plugin reloading on change is deactivated; see world-specific JSON settings.");
                return;
            }
            logger().info("ℹ️ Detected jar changes, reloading all plugins...");
            serverThreadDispatcher.dispatch(() ->
                    this.executeDelayed(5, this::reloadPluginsAfterClosingWindows));
        }, 15, TimeUnit.SECONDS);

        // Watcher start
        try {
            // e.g. directory for plugins
            Path pluginsDir = Paths.get("Plugins");
            fileWatcher = new PluginFileWatcher(pluginsDir, debouncer, serverThreadDispatcher::dispatch);

            // Register all plugins that implement listeners
            for (Plugin plugin : this.getAllPlugins()) {
                if (plugin instanceof FileChangeListener listener) {
                    Path pluginDir = Paths.get(plugin.getPath());
                    fileWatcher.addSettingsDirectory(pluginDir, listener);
                    try (java.util.stream.Stream<Path> files = Files.list(pluginDir)) {
                        List<Path> settings = files
                                .filter(path -> {
                                    String name = path.getFileName().toString();
                                    return name.startsWith("settings.") && name.endsWith(".json");
                                })
                                .toList();
                        for (Path setting : settings) fileWatcher.addSettingsFile(setting, listener);
                        if (settings.isEmpty()) logger().info("Plugin has no settings file: " + plugin.getPath());
                    }
                    fileWatcher.addListener((FileChangeListener) plugin);
                }
            }

            logger().info("✅ File watcher started on " + pluginsDir);
        } catch (IOException e) {
            logger().fatal("Error while starting file watcher: " + e.getMessage());
            e.printStackTrace();
        }

        // register plugin settings
        PlayerPluginSettingsOverlay.registerPlayerPluginSettings(new ToolsPlayerPluginSettings(getDescription("version")));
        PlayerPluginSettingsOverlay.registerPlayerPluginData(new ToolsPlayerPluginData(getDescription("version")));
        PlayerPluginSettingsOverlay.registerPlayerPluginAdminSettings(
                new PlayerPluginAdminSettings(getDescription("name"), getDescription("version"),
                        () -> s.adminSettingsEntries(), () -> {
                            s.initSettings();
                            de.omegazirkel.risingworld.tools.ui.theme.UITheme.load(s.uiTheme);
                        }));
        PluginInfoStatusProviders.registerProvider(
                new ToolsPluginInfoStatusProvider(getDescription("name"), getDescription("version"), pluginCMD));
        Player[] connectedPlayers = Server.getAllPlayers();
        if (connectedPlayers != null) {
            for (Player player : connectedPlayers) {
                if (player != null && player.isConnected()) {
                    InventoryOverlayPanel.remove(player);
                    InventoryOverlayPanel.removeMenu(player);
                    PlayerPluginSettingsOverlay.detachManager(player);
                    InventorySidebar.hide(player);
                    ItemInspectorPanel.clear(player);
                    player.hideInventory();
                }
            }
        }
        logger().info("✅ " + this.getName() + " Plugin is enabled version:" + this.getDescription("version"));
    }

    /**
     *
     */
    @Override
    public void onDisable() {
        de.omegazirkel.risingworld.tools.ui.NpcPositioningOverlay.cancelAll();
        de.omegazirkel.risingworld.tools.bridge.AdvancedChatBridge.clear();
        de.omegazirkel.risingworld.tools.bridge.MapLayers.clear();
        de.omegazirkel.risingworld.tools.bridge.MapDataBridge.clear();
        removeMapSetup.run();
        activeTools = null;
        if (serverThreadDispatcher != null) {
            serverThreadDispatcher.close();
        }
        for (Player player : Server.getAllPlayers()) {
            if (player != null && player.isConnected()) {
                InventoryOverlayPanel.remove(player);
                InventoryOverlayPanel.removeMenu(player);
                PlayerPluginSettingsOverlay.detachManager(player);
                InventorySidebar.hide(player);
                ItemInspectorPanel.clear(player);
                InventorySidebar.clear(player);
                player.hideInventory();
                player.closeAllActiveUIWindows();
            }
        }
        logger().warn("⚠️ Disabling " + this.getName() + " and shutting down services...");

        if (threadDiagnostics != null) {
            threadDiagnostics.close();
            threadDiagnostics = null;
        }
        if (pluginUpdateService != null) {
            pluginUpdateService.close();
            pluginUpdateService = null;
            activePluginUpdateService = null;
            pluginUpdateActions = null;
        }
        if (gameConnectorService != null) {
            if (managerErasureRegistration != null) managerErasureRegistration.close();
            try { if (managerErasureFeature != null) managerErasureFeature.close(); }
            catch (Exception ex) { logger().warn("Failed to close Manager erasure feature: " + ex.getMessage()); }
            gameConnectorService.stop();
            gameConnectorService = null;
        }

        // 1. Close file watcher to prevent further actions
        if (fileWatcher != null) {
            fileWatcher.close();
            logger().info("File watcher closed.");
        }

        if (debouncer != null) {
            debouncer.shutdown();
            logger().info("Reload debouncer shut down.");
        }

        SharedIndicatorManager.stop();
        PluginInfoStatusProviders.unregisterProvider(getDescription("name"));
        if (playerErasureService != null) {
            try { playerErasureService.close(); }
            catch (SQLException ex) { logger().warn("Failed to close player erasure journal: " + ex.getMessage()); }
            playerErasureService = null;
        }
        playerSettings = null;
        if (sqliteCon != null) {
            try {
                sqliteCon.close();
            } catch (SQLException ex) {
                logger().warn("Failed to close Tools database connection: " + ex.getMessage());
            }
            sqliteCon = null;
        }
        // 2. Shut down all WebSocket clients
        WSClientEndpoint.shutdownAll();

        // 3. Shut down the logging framework as the very last step
        // This now only stops the contexts, but leaves Log4j running for reloads.
        OZLogger.shutdownAll();
    }

    public void onPlayerSpawn(PlayerSpawnEvent event) {
        Player consentPlayer = event.getPlayer();
        if (consentPlayer != null && !consentPlayer.hasAttribute("tools.privacy.loginNoticeShown")) {
            consentPlayer.setAttribute("tools.privacy.loginNoticeShown", true);
            var purposes = de.omegazirkel.risingworld.tools.ExternalDataConsent.spawnNoticePurposes();
            boolean pending = purposes.stream().anyMatch(purpose -> de.omegazirkel.risingworld.tools.ExternalDataConsent.status(
                    consentPlayer.getDbID(), purpose) == de.omegazirkel.risingworld.tools.ExternalDataConsent.Status.PENDING);
            boolean declined = purposes.stream().anyMatch(purpose -> de.omegazirkel.risingworld.tools.ExternalDataConsent.status(
                    consentPlayer.getDbID(), purpose) == de.omegazirkel.risingworld.tools.ExternalDataConsent.Status.DECLINED);
            if (pending) consentPlayer.showInfoMessageBox(t.get("tc.privacy.login.title", consentPlayer),
                    t.get("tc.privacy.login.notice", consentPlayer));
            if (declined && "warn".equals(s.privacyRejectAction)) consentPlayer.showWarningMessageBox(t.get("tc.privacy.login.title", consentPlayer),
                    t.get("tc.privacy.login.declined", consentPlayer));
        }
        if (s.enablePluginWelcomeMessage) {
            Player player = event.getPlayer();
            player.sendTextMessage(t.get("tc.msg.plugin.welcome", player)
                    .replace("PH_PLUGIN_NAME", getDescription("name"))
                    .replace("PH_PLUGIN_CMD", pluginCMD)
                    .replace("PH_PLUGIN_VERSION", getDescription("version")));
        }
        // Playersettings below
        SharedIndicatorManager.refreshAllPlayers();
    }

    public void onPlayerConnect(PlayerConnectEvent event) {
        Player player = event.getPlayer();
        if (playerErasureService != null && player != null
                && de.omegazirkel.risingworld.tools.privacy.PlayerErasureService.isPending(player.getDbID())) {
            playerErasureService.disconnectPendingPlayer(player);
            return;
        }
        SharedIndicatorManager.refreshAllPlayers();
    }

    public void onPlayerDisconnect(PlayerDisconnectEvent event) {
        de.omegazirkel.risingworld.tools.ui.NpcPositioningOverlay.cancel(event.getPlayer());
        ItemInspectorPanel.clear(event.getPlayer());
        InventorySidebar.clear(event.getPlayer());
        SharedIndicatorManager.hide(event.getPlayer());
        if (event.getPlayer() != null) event.getPlayer().deleteAttribute("tools.privacy.loginNoticeShown");
    }

    public void onPlayerToggleInventory(PlayerToggleInventoryEvent event) {
        if (activeTools != this || event.isCancelled()) return;
        Player player = event.getPlayer();
        if (event.isVisible() && event.getStorage() == null) {
            SharedIndicatorManager.hide(player);
            InventoryOverlayPanel.show(player);
            ItemInspectorPanel.inventoryOpened(player);
            InventorySidebar.show(player);
        } else {
            InventorySidebar.hide(player);
            ItemInspectorPanel.inventoryClosed(player);
            InventoryOverlayPanel.remove(player);
            SharedIndicatorManager.refresh(player);
        }
    }

    public void onPlayerUITextFieldChange(PlayerUITextFieldChangeEvent event) {
        de.omegazirkel.risingworld.tools.ui.NpcPositioningOverlay.fieldChanged(event);
        AdminPluginSettingsPanel.handleTextFieldChange(event);
        ToolsPlayerPluginSettingsPanel.handleTextFieldChange(event);
    }

    public void onPlayerCommand(PlayerCommandEvent event) {
        String[] commandArgs = event.getCommand().strip().split("\\s+");
        if (!commandArgs[0].contentEquals("/" + pluginCMD)) {
            event.setCancelled(true);
            return;
        }
        String command = "";
        if (commandArgs.length > 1) {
            command = commandArgs[1];
        }
        Player player = event.getPlayer();
        switch (command) {
            case "delete":
                if (playerErasureService != null) playerErasureService.command(player, commandArgs);
                else player.showInfoMessageBox(t.get("tc.privacy.erasure.title", player),
                        t.get("tc.privacy.erasure.unavailable", player));
                break;
            case "status":
            case "info":
                PluginInfoStatusProviders.show(player, getDescription("name"));
                break;
            case "open":
                PluginMenuManager.showMainMenu(player);
                break;
            case "config":
                PlayerPluginSettingsOverlay.openManager(player);
                break;
            case "privacy":
                if (commandArgs.length == 2) {
                    ToolsPrivacyOverlay.show(player);
                    break;
                }
                if (!player.isAdmin()) break;
                int page;
                try { page = Math.max(1, Integer.parseInt(commandArgs[2])); }
                catch (NumberFormatException ignored) { page = 1; }
                var declined = de.omegazirkel.risingworld.tools.ExternalDataConsent.declinedPlayers();
                int first = (int) Math.min(declined.size(), ((long) page - 1L) * 20L);
                int last = Math.min(declined.size(), first + 20);
                player.sendTextMessage(t.get("tc.privacy.admin.header", player)
                        .replace("PH_COUNT", String.valueOf(declined.size()))
                        .replace("PH_PAGE", String.valueOf(page)));
                for (var row : declined.subList(first, last)) {
                    player.sendTextMessage(t.get("tc.privacy.admin.row", player)
                            .replace("PH_DBID", String.valueOf(row.dbId()))
                            .replace("PH_PURPOSE", t.get("tc.privacy.purpose."
                                    + row.purpose().name().toLowerCase(java.util.Locale.ROOT), player)));
                }
                break;
            case "help":
            case "":
            default:
                player.sendTextMessage(c.okay + this.getName() + c.endTag + "\n "
                        + t.get("tc.cmd.help", player).replace("PH_PLUGIN_CMD", pluginCMD));
                break;
        }
    }

    public void onSettingsChanged(Path settingsPath) {
        s.initSettings(settingsPath.toString());
        de.omegazirkel.risingworld.tools.ui.theme.UITheme.load(s.uiTheme);
        de.omegazirkel.risingworld.tools.WSClientEndpoint.refreshGlobalAccess();
        configureThreadDiagnostics();
        if (gameConnectorService != null) {
            gameConnectorService.stop();
            gameConnectorService = new GameConnectorService((OZTools) this, s, serverThreadDispatcher);
            rebindGameConnectorFeatures();
            gameConnectorService.start();
        }
    }

    private void configureThreadDiagnostics() {
        if (threadDiagnostics != null) {
            threadDiagnostics.close();
        }
        threadDiagnostics = ThreadDiagnostics.create(s.threadDiagnosticsEnabled,
                OZLogger.getInstance("OZ.ThreadDiagnostics")::info);
        threadDiagnostics.start();
    }

    public static PluginSettings getSettings() {
        return s;
    }

    public static PlayerSettings playerSettings() {
        return playerSettings;
    }

    public static AutoCloseable registerGameConnectorFeature(String eventName) {
        return registerGameConnectorFeature(eventName, () -> { });
    }

    public static AutoCloseable registerGameConnectorFeature(String eventName, Runnable onReady) {
        return addGameConnectorRegistration(runtime -> runtime.gameConnectorService.registerFeature(eventName, () -> {
            if (runtime.serverThreadDispatcher != null) runtime.serverThreadDispatcher.dispatch(onReady);
        }));
    }

    public static AutoCloseable registerGameConnectorRequest(String feature, Function<JsonObject, JsonObject> handler) {
        return addGameConnectorRegistration(runtime -> runtime.gameConnectorService.registerRequest(feature, handler));
    }

    public static AutoCloseable registerGameConnectorDocumentRequest(String feature, Function<JsonObject, JsonObject> handler) {
        return addGameConnectorRegistration(runtime -> runtime.gameConnectorService.registerDocumentRequest(feature, handler));
    }

    private static AutoCloseable addGameConnectorRegistration(Function<OZToolsRuntime, AutoCloseable> register) {
        OZToolsRuntime runtime = activeTools;
        GameConnectorFeatureRegistration registration = new GameConnectorFeatureRegistration(register);
        connectorFeatureRegistrations.add(registration);
        // Plugins may be enabled before Tools during a full reload. Keep their
        // declaration until Tools is available and binds it during onEnable.
        try {
            if (runtime != null && runtime.gameConnectorService != null) registration.bind(runtime);
        } catch (RuntimeException ex) {
            registration.close();
            throw ex;
        }
        return registration;
    }

    private void rebindGameConnectorFeatures() {
        for (GameConnectorFeatureRegistration registration : connectorFeatureRegistrations) {
            registration.bind(this);
        }
    }

    public static boolean isGameConnectorFeatureReady(String feature) {
        OZToolsRuntime runtime = activeTools;
        GameConnectorService connector = runtime == null ? null : runtime.gameConnectorService;
        return connector != null && connector.isFeatureReady(feature);
    }

    public static boolean publishGameConnectorEvent(String eventName, JsonElement data) {
        OZToolsRuntime runtime = activeTools;
        return runtime != null && runtime.gameConnectorService != null
                && runtime.gameConnectorService.publishFeatureEvent(eventName, data);
    }

    static boolean authorizeNativeWebRequest(HttpRequestEvent event, boolean requireCredential) {
        OZToolsRuntime runtime = activeTools;
        if (runtime != null && runtime.gameConnectorService != null) {
            return runtime.gameConnectorService.authorizeRoute(event, requireCredential);
        }
        if (event != null) {
            event.setResponseCode(401);
            event.setResponseHeader("WWW-Authenticate", "Bearer");
            event.setContentType("application/json; charset=utf-8");
            event.setResponseBody("{\"error\":\"unauthorized\"}");
        }
        return false;
    }
}
