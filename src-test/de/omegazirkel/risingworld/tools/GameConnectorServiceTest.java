package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.Test;
import de.omegazirkel.risingworld.tools.bridge.MapSetupBridge.Action;
import de.omegazirkel.risingworld.tools.settings.JsonSettingsFile;

public class GameConnectorServiceTest {
    @org.junit.Rule public org.junit.rules.TemporaryFolder temp = new org.junit.rules.TemporaryFolder();

    @Test public void setupOnlyEnablesTheConfirmedGlobalSwitch() throws Exception {
        Path path = temp.newFile("settings.world.json").toPath();
        Files.copy(Path.of("src/settings.default.json"), path, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        var original = JsonSettingsFile.loadFlat(path);
        assertTrue(PluginSettings.enableMapAccess(path, Action.MANAGER) == null);
        assertTrue(original.equals(JsonSettingsFile.loadFlat(path)));
        assertTrue(path.equals(PluginSettings.enableMapAccess(path, Action.ROUTES)));
        original.put("web.allowRoutes", "true");
        assertTrue(original.equals(JsonSettingsFile.loadFlat(path)));
        assertTrue(path.equals(PluginSettings.enableMapAccess(path, Action.CONNECTOR)));
        original.put("web.useWebsockets", "true");
        assertTrue(original.equals(JsonSettingsFile.loadFlat(path)));
    }

    @Test public void requiresExplicitServerPluginWebExposure() throws Exception {
        Path server=Files.createTempDirectory("oz-tools-connector");
        Path plugin=Files.createDirectories(server.resolve("Plugins/OZTools"));
        Files.writeString(server.resolve("server.properties"),"Server_WebserverExposePlugins=true\n");
        assertTrue(GameConnectorService.pluginWebExposureEnabled(plugin.toString()));
        Files.writeString(server.resolve("server.properties"),"Server_WebserverExposePlugins=False\n");
        assertFalse(GameConnectorService.pluginWebExposureEnabled(plugin.toString()));
    }
}
