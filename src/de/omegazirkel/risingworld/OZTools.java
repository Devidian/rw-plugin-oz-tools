package de.omegazirkel.risingworld;

import java.nio.file.Path;
import java.util.List;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.function.Function;

import de.omegazirkel.risingworld.tools.FileChangeListener;
import de.omegazirkel.risingworld.tools.OZLogger;
import de.omegazirkel.risingworld.tools.PlayerSettings;
import de.omegazirkel.risingworld.tools.PluginSettings;
import de.omegazirkel.risingworld.tools.PluginUpdateService;
import net.risingworld.api.events.EventMethod;
import net.risingworld.api.events.Listener;
import net.risingworld.api.events.player.PlayerCommandEvent;
import net.risingworld.api.events.player.PlayerConnectEvent;
import net.risingworld.api.events.player.PlayerDisconnectEvent;
import net.risingworld.api.events.player.PlayerSpawnEvent;
import net.risingworld.api.events.player.ui.PlayerToggleInventoryEvent;
import net.risingworld.api.events.player.ui.PlayerUITextFieldChangeEvent;
import net.risingworld.api.objects.Player;

/** Rising World entry point; shared runtime behavior lives in {@link OZToolsRuntime}. */
public final class OZTools extends OZToolsRuntime implements Listener, FileChangeListener {
    public static void runAfterModalClose(Player player, Runnable action) {
        OZToolsRuntime.runAfterModalClose(player, action);
    }
    /** Dispatches a UI lifecycle change while Tools owns the server-thread dispatcher. */
    public static void dispatchPluginUiChange(Runnable action) {
        OZToolsRuntime.dispatchPluginUiChange(action);
    }
    public static void checkPluginUpdates() { OZToolsRuntime.checkPluginUpdates(); }
    public static void checkPluginUpdates(Player player) { OZToolsRuntime.checkPluginUpdates(player); }
    public static void checkPluginUpdates(Player player, Runnable onCompleted) {
        OZToolsRuntime.checkPluginUpdates(player, onCompleted);
    }
    public static void refreshPluginCatalog(Player player, Runnable onCompleted) {
        OZToolsRuntime.refreshPluginCatalog(player, onCompleted);
    }
    public static void checkPluginUpdate(String pluginName, Player player, Runnable onCompleted) {
        OZToolsRuntime.checkPluginUpdate(pluginName, player, onCompleted);
    }
    public static PluginUpdateService.Result pluginUpdateResult(String pluginName) {
        return OZToolsRuntime.pluginUpdateResult(pluginName);
    }
    public static PluginUpdateService pluginUpdateService() { return OZToolsRuntime.pluginUpdateService(); }
    public static String getPlayerLanguage(Player player) { return OZToolsRuntime.getPlayerLanguage(player); }
    public static void installPluginUpdate(String pluginName, Player player, Runnable onStateChanged) {
        OZToolsRuntime.installPluginUpdate(pluginName, player, onStateChanged);
    }
    public static void installPluginUpdates(List<String> pluginNames, Player player, Runnable onStateChanged) {
        OZToolsRuntime.installPluginUpdates(pluginNames, player, onStateChanged);
    }
    public static void reinstallPlugin(String pluginName, Player player, Runnable onStateChanged) {
        OZToolsRuntime.reinstallPlugin(pluginName, player, onStateChanged);
    }
    public static void uninstallPlugin(String pluginName, Player player, Runnable onStateChanged) {
        OZToolsRuntime.uninstallPlugin(pluginName, player, onStateChanged);
    }
    public static OZLogger logger() { return OZToolsRuntime.logger(); }
    public static PluginSettings getSettings() { return OZToolsRuntime.getSettings(); }
    public static PlayerSettings playerSettings() { return OZToolsRuntime.playerSettings(); }
    public static AutoCloseable registerGameConnectorFeature(String eventName) {
        return OZToolsRuntime.registerGameConnectorFeature(eventName);
    }
    public static AutoCloseable registerGameConnectorFeature(String eventName, Runnable onReady) {
        return OZToolsRuntime.registerGameConnectorFeature(eventName, onReady);
    }
    /** Registers a Manager feature whose authenticated requests run on the game server thread. */
    public static AutoCloseable registerGameConnectorRequest(String feature, Function<JsonObject, JsonObject> handler) {
        return OZToolsRuntime.registerGameConnectorRequest(feature, handler);
    }

    public static AutoCloseable registerGameConnectorDocumentRequest(String feature, Function<JsonObject, JsonObject> handler) {
        return OZToolsRuntime.registerGameConnectorDocumentRequest(feature, handler);
    }
    public static boolean isGameConnectorFeatureReady(String feature) {
        return OZToolsRuntime.isGameConnectorFeatureReady(feature);
    }
    public static boolean publishGameConnectorEvent(String eventName, JsonElement data) {
        return OZToolsRuntime.publishGameConnectorEvent(eventName, data);
    }
    @Override
    public void onEnable() {
        super.onEnable();
        registerEventListener(this);
    }

    @Override public void onDisable() { super.onDisable(); }
    @Override public void onSettingsChanged(Path settingsPath) { super.onSettingsChanged(settingsPath); }

    @Override @EventMethod
    public void onPlayerSpawn(PlayerSpawnEvent event) { super.onPlayerSpawn(event); }
    @Override @EventMethod
    public void onPlayerConnect(PlayerConnectEvent event) { super.onPlayerConnect(event); }
    @Override @EventMethod
    public void onPlayerDisconnect(PlayerDisconnectEvent event) { super.onPlayerDisconnect(event); }
    @EventMethod
    public void onPositioningKey(net.risingworld.api.events.player.PlayerKeyEvent event) {
        de.omegazirkel.risingworld.tools.ui.NpcPositioningOverlay.keyPressed(event);
    }
    @Override @EventMethod
    public void onPlayerToggleInventory(PlayerToggleInventoryEvent event) { super.onPlayerToggleInventory(event); }
    @Override @EventMethod
    public void onPlayerUITextFieldChange(PlayerUITextFieldChangeEvent event) {
        super.onPlayerUITextFieldChange(event);
    }
    @Override @EventMethod
    public void onPlayerCommand(PlayerCommandEvent event) { super.onPlayerCommand(event); }
}
