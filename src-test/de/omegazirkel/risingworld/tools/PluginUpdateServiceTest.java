package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.net.http.HttpHeaders;
import java.util.Map;
import java.util.List;
import java.nio.charset.StandardCharsets;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import org.junit.Test;

import com.google.gson.JsonParser;

public class PluginUpdateServiceTest {
    @Test
    public void reloadUsesRunningVersionAndKeepsReleaseMetadata() {
        var old = new PluginUpdateService.Result("1.0", "1.1", "url", "notes",
                PluginUpdateService.State.UPDATE_AVAILABLE, 123L);
        var current = PluginUpdateService.reconcileInstalled(old, "1.1");
        assertEquals(new PluginUpdateService.Result("1.1", "1.1", "url", "notes",
                PluginUpdateService.State.CURRENT, 123L), current);
        assertEquals(old, PluginUpdateService.reconcileInstalled(current, "1.0"));
        assertEquals(old, PluginUpdateService.reconcileInstalled(old, null));
        assertEquals(old, PluginUpdateService.reconcileInstalled(old, "9999999999999999"));
    }

    @Test
    public void blocksOnlyWindowsUpdatesAndAllowsFreshInstallations() {
        assertFalse(PluginUpdateService.isInstallationSupported("Windows 11", true));
        assertFalse(PluginUpdateService.isInstallationSupported("Windows Server 2022", true));
        assertFalse(PluginUpdateService.isInstallationSupported("WINDOWS 10", true));
        assertTrue(PluginUpdateService.isInstallationSupported("Windows 11", false));
        assertTrue(PluginUpdateService.isInstallationSupported("Windows Server 2022", false));
        assertTrue(PluginUpdateService.isInstallationSupported("Linux", false));
        assertTrue(PluginUpdateService.isInstallationSupported("Linux", true));
        assertTrue(PluginUpdateService.isInstallationSupported("Darwin", true));
        assertTrue(PluginUpdateService.isInstallationSupported("Mac OS X", true));
    }

    @Test
    public void allowsWindowsUpdatesOnlyAfterExplicitOptIn() {
        assertFalse(PluginUpdateService.isInstallationSupported("Windows Server 2022", true, false));
        assertTrue(PluginUpdateService.isInstallationSupported("Windows Server 2022", true, true));
        assertTrue(PluginUpdateService.isInstallationSupported("Linux", true, false));
    }

    @Test
    public void extractsCanonicalGitHubRepositoriesOnly() {
        assertEquals("Devidian/rw-plugin-oz-tools", PluginUpdateService.repositoryFrom(
                "https://api.github.com/repos/Devidian/rw-plugin-oz-tools/releases/latest"));
        assertEquals("Devidian/rw-plugin-oz-tools", PluginUpdateService.repositoryFrom(
                "https://github.com/Devidian/rw-plugin-oz-tools/releases/latest"));
        assertNull(PluginUpdateService.repositoryFrom("https://example.invalid/Devidian/rw-plugin-oz-tools"));
        assertNull(PluginUpdateService.repositoryFrom("https://github.com/invalid repository"));
    }

    @Test
    public void comparesReleaseVersionsNumerically() {
        assertEquals(0, PluginUpdateService.compare("v0.22.3", "0.22.3"));
        assertEquals(1, PluginUpdateService.compare("0.22.10", "0.22.3"));
        assertEquals(-1, PluginUpdateService.compare("0.22.2", "0.22.3"));
        assertEquals(0, PluginUpdateService.compare("1.2", "1.2.0"));
    }

    @Test
    public void selectsOnlyZipReleaseAssets() throws Exception {
        String asset = PluginUpdateService.selectZipAsset(JsonParser.parseString("""
                {"assets":[
                  {"name":"checksums.txt","browser_download_url":"https://example.invalid/checksums"},
                  {"name":"OZTools-0.22.3.zip","browser_download_url":"https://example.invalid/tools.zip"}
                ]}""").getAsJsonObject());
        assertEquals("https://example.invalid/tools.zip", asset);
    }

    @Test
    public void bundledCatalogueIncludesBossesFactionsAndStargate() {
        assertTrue(PluginUpdateService.managedPluginNames().contains("OZ - Bosses"));
        assertTrue(PluginUpdateService.managedPluginNames().contains("OZ - Factions"));
        assertTrue(PluginUpdateService.managedPluginNames().contains("OZ - Stargate"));
        assertTrue(PluginUpdateService.ozCatalogPluginNames().contains("OZ - Map"));
        assertTrue(PluginUpdateService.ozCatalogPluginNames().contains("OZ - Inventory Utils"));
    }

    @Test
    public void exposesCatalogOrderAndSeparatesNonOzEntries() {
        assertEquals(List.of("OZ - Tools", "OZ - Events", "OZ - Wallet"),
                PluginUpdateService.ozCatalogPluginNames().stream().limit(3).toList());
        assertEquals(List.of("RespawnNpc", "RespawnChest", "RepairChest", "EggAlarm", "Musik", "Feuerwerk"),
                List.copyOf(PluginUpdateService.externalCatalogPluginNames()));
        assertTrue(PluginUpdateService.isExternalCatalogPlugin("RepairChest"));
        assertFalse(PluginUpdateService.managedPluginNames().contains("RepairChest"));
    }

    @Test
    public void legacyRemoteRefreshHonorsOzMembershipAndRetainsBundledOrderAndExternalEntries() throws Exception {
        var merged = PluginUpdateService.refreshedCatalog("""
                {"schemaVersion":1,"plugins":[
                  {"name":"New","repository":"Devidian/rw-plugin-oz-new","directory":"New"},
                  {"name":"OZ - Events","repository":"Devidian/rw-plugin-oz-events","directory":"OZEvents"},
                  {"name":"OZ - Tools","repository":"Devidian/rw-plugin-oz-tools","directory":"OZTools"}]}
                """);
        assertEquals(List.of("OZ - Tools", "OZ - Events", "New", "RespawnNpc", "RespawnChest", "RepairChest", "EggAlarm", "Musik", "Feuerwerk"),
                List.copyOf(merged.keySet()));
        assertTrue(PluginUpdateService.isTrustedRepository(merged.get("RepairChest"), "mahagst/rw-repair-chest"));
        assertFalse(PluginUpdateService.isTrustedRepository(merged.get("RepairChest"), "other/rw-repair-chest"));
        assertTrue(PluginUpdateService.isTrustedRepository(null, "another/installed-plugin"));
        assertFalse(PluginUpdateService.isTrustedRepository(null, null));
    }

    @Test
    public void requiresConfiguredExternalAssetAndMatchingPackagedIdentity() throws Exception {
        var assets = JsonParser.parseString("""
                {"assets":[{"name":"Sources.zip","browser_download_url":"first"},
                           {"name":"Test.zip","browser_download_url":"verified"}]}
                """).getAsJsonObject();
        assertEquals("verified", PluginUpdateService.selectZipAsset(assets, "Test.zip"));
        org.junit.Assert.assertThrows(IOException.class, () -> PluginUpdateService.selectZipAsset(assets, "Changed.zip"));
        var entry = new PluginUpdateService.CatalogEntry("example/test", "Test", "Test.zip", "Test.jar");
        Path root = Files.createTempDirectory("external-plugin");
        try {
            Path source = Files.createDirectory(root.resolve("Test"));
            try (var jar = new JarOutputStream(Files.newOutputStream(source.resolve("Test.jar")))) {
                jar.putNextEntry(new JarEntry("resources/plugin.yml"));
                jar.write("name: Test\nversion: 1.0.0\n".getBytes(StandardCharsets.UTF_8));
            }
            PluginUpdateService.validateExternalPackage(root, source, entry, "Test", "v1.0.0");
            org.junit.Assert.assertThrows(IOException.class,
                    () -> PluginUpdateService.validateExternalPackage(root, source, entry, "Other", "v1.0.0"));
            org.junit.Assert.assertThrows(IOException.class,
                    () -> PluginUpdateService.validateExternalPackage(root, source, entry, "Test", "v2"));
            Files.createFile(source.resolve("Other.jar"));
            org.junit.Assert.assertThrows(IOException.class,
                    () -> PluginUpdateService.validateExternalPackage(root, source, entry, "Test", "v1.0.0"));
        } finally {
            PluginUpdateService.deleteTree(root);
        }
    }

    @Test
    public void parsesStrictOzPluginCatalogue() throws Exception {
        var catalog = PluginUpdateService.parseCatalog("""
                {
                  "schemaVersion": 1,
                  "plugins": [
                    {
                      "name": "OZ - Bosses",
                      "repository": "Devidian/rw-plugin-oz-bosses",
                      "directory": "OZBosses"
                    }
                  ]
                }
                """);

        assertEquals("Devidian/rw-plugin-oz-bosses", catalog.get("OZ - Bosses").repository());
        assertEquals("OZBosses", catalog.get("OZ - Bosses").directory());
    }

    @Test
    public void rejectsExternalOrUnsafeCatalogueEntries() throws Exception {
        assertInvalidCatalogue("""
                {
                  "schemaVersion": 1,
                  "plugins": [
                    {
                      "name": "Unsafe",
                      "repository": "OtherOwner/plugin",
                      "directory": "Unsafe"
                    }
                  ]
                }
                """);
        assertInvalidCatalogue("""
                {
                  "schemaVersion": 1,
                  "plugins": [
                    {
                      "name": "OZ - Bosses",
                      "repository": "Devidian/rw-plugin-oz-bosses",
                      "directory": "../OZBosses"
                    }
                  ]
                }
                """);
    }

    @Test
    public void rejectsReleasesWithoutZipAsset() throws Exception {
        try {
            PluginUpdateService.selectZipAsset(JsonParser.parseString("{\"assets\":[]}").getAsJsonObject());
            fail("Expected missing ZIP asset to fail");
        } catch (IOException expected) {
            assertEquals("No ZIP release asset", expected.getMessage());
        }
    }

    @Test
    public void preservesSettingsAndSqliteFilesDuringReplacement() throws Exception {
        Path installed = Files.createTempDirectory("installed-plugin");
        Path replacement = Files.createTempDirectory("replacement-plugin");
        Files.writeString(installed.resolve("settings.world.json"), "{\"configured\":true}");
        Files.writeString(installed.resolve("players.db"), "database");
        Files.writeString(installed.resolve("players.db-wal"), "wal");
        Files.writeString(installed.resolve("shop-zones.json"), "shops");
        Files.createDirectories(installed.resolve("i18n"));
        Files.writeString(installed.resolve("i18n/de.json"), "old translation");
        Files.writeString(installed.resolve("system-offers.default.json"), "old-defaults");
        Files.writeString(replacement.resolve("system-offers.default.json"), "new-defaults");
        Files.createDirectories(replacement.resolve("i18n"));
        Files.writeString(replacement.resolve("i18n/de.json"), "new translation");
        Files.writeString(installed.resolve("readme.txt"), "do-not-copy");

        Files.createDirectories(installed.resolve("lib"));
        Files.createDirectories(replacement.resolve("lib"));
        Files.writeString(installed.resolve("lib/httpcore5-5.4.jar"), "old");
        Files.writeString(replacement.resolve("lib/httpcore5-5.5.1.jar"), "new");
        Files.createFile(replacement.resolve("OZTools.jar"));
        PluginUpdateService.preserveLocalFiles(installed, replacement);
        assertFalse(Files.exists(replacement.resolve("lib/httpcore5-5.4.jar")));
        assertEquals("new", Files.readString(replacement.resolve("lib/httpcore5-5.5.1.jar")));

        assertEquals("{\"configured\":true}", Files.readString(replacement.resolve("settings.world.json")));
        assertEquals("database", Files.readString(replacement.resolve("players.db")));
        assertEquals("wal", Files.readString(replacement.resolve("players.db-wal")));
        assertEquals("shops", Files.readString(replacement.resolve("shop-zones.json")));
        assertEquals("new-defaults", Files.readString(replacement.resolve("system-offers.default.json")));
        assertEquals("new translation", Files.readString(replacement.resolve("i18n/de.json")));
        assertEquals("do-not-copy", Files.readString(replacement.resolve("readme.txt")));
    }

    @Test
    public void replacesPluginFilesInPlaceAndRemovesObsoletePackageFiles() throws Exception {
        Path installed = Files.createTempDirectory("installed-plugin");
        Path replacement = Files.createTempDirectory("replacement-plugin");
        Path backup = installed.resolveSibling("installed-plugin.oz-backup");
        Files.writeString(installed.resolve("plugin.jar"), "old");
        Files.createDirectories(installed.resolve("lib"));
        Files.writeString(installed.resolve("lib/obsolete.jar"), "obsolete");
        Files.writeString(installed.resolve("settings.world.json"), "configured=true");
        Files.writeString(installed.resolve("wallet.db"), "persistent-data");
        Files.writeString(replacement.resolve("plugin.jar"), "new");
        Files.writeString(replacement.resolve("settings.world.json"), "configured=true");
        Files.createDirectories(replacement.resolve("lib"));
        Files.writeString(replacement.resolve("lib/current.jar"), "current");

        PluginUpdateService.replaceInPlace(installed, replacement, backup);

        assertEquals("new", Files.readString(installed.resolve("plugin.jar")));
        assertEquals("configured=true", Files.readString(installed.resolve("settings.world.json")));
        assertEquals("persistent-data", Files.readString(installed.resolve("wallet.db")));
        assertEquals("current", Files.readString(installed.resolve("lib/current.jar")));
        assertFalse(Files.exists(installed.resolve("lib/obsolete.jar")));
        assertFalse(Files.exists(backup));
    }

    @Test
    public void deletesNestedStagingTree() throws Exception {
        Path staging = Files.createTempDirectory("oz-update-");
        Path nestedFile = staging.resolve("content/OZAdminUtils/plugin.jar");
        Files.createDirectories(nestedFile.getParent());
        Files.writeString(nestedFile, "plugin");

        PluginUpdateService.deleteTree(staging);

        assertFalse(Files.exists(staging));
    }

    @Test
    public void movesCompletePluginDirectoryToHiddenRollbackFolder() throws Exception {
        Path plugins = Files.createTempDirectory("plugins");
        Path installed = plugins.resolve("OZExample");
        Files.createDirectories(installed);
        Files.writeString(installed.resolve("plugin.jar"), "plugin");
        Files.writeString(installed.resolve("settings.world.json"), "configured=true");

        Path archived = PluginUpdateService.moveToUninstalled(installed, plugins.resolve(".oz-uninstalled"));

        assertFalse(Files.exists(installed));
        assertTrue(archived.startsWith(plugins.resolve(".oz-uninstalled")));
        assertEquals("plugin", Files.readString(archived.resolve("plugin.jar")));
        assertEquals("configured=true", Files.readString(archived.resolve("settings.world.json")));
    }

    @Test
    public void excludesTemporaryUpdateDirectoriesFromWatching() {
        assertTrue(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/OZMap/.~tmp~")));
        assertTrue(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/OZMap/.~tmp~/OZMap.jar")));
        assertFalse(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/OZMap/OZMap.jar")));
        assertTrue(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/.oz-update-123/content/OZGPS")));
        assertTrue(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/OZGPS.oz-backup/settings.world.json")));
        assertTrue(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/.oz-uninstalled/OZGPS-1/OZGPS.jar")));
        assertFalse(PluginFileWatcher.isTransientUpdatePath(Path.of("Plugins/OZGPS/settings.world.json")));
    }

    @Test
    public void normalizesConfiguredPlayerLanguageValues() {
        assertEquals(ToolsPlayerPreferences.LANGUAGE_SOURCE_SYSTEM,
                ToolsPlayerPreferences.normalizeLanguageSource("unexpected"));
        assertEquals(ToolsPlayerPreferences.LANGUAGE_SOURCE_GAME,
                ToolsPlayerPreferences.normalizeLanguageSource("GAME"));
        assertEquals("de", ToolsPlayerPreferences.normalizeLanguageCode("de-DE"));
        assertEquals("en", ToolsPlayerPreferences.normalizeLanguageCode("123"));
    }

    @Test
    public void recognizesOnlyAReportedFutureGitHubRateLimit() {
        long futureSeconds = (System.currentTimeMillis() / 1000L) + 60;
        assertEquals(futureSeconds * 1000L, PluginUpdateService.rateLimitResetEpochMillis(
                headers(Map.of("X-RateLimit-Remaining", "0", "X-RateLimit-Reset", String.valueOf(futureSeconds)))));
        assertEquals(0L, PluginUpdateService.rateLimitResetEpochMillis(
                headers(Map.of("X-RateLimit-Remaining", "1", "X-RateLimit-Reset", String.valueOf(futureSeconds)))));
        assertEquals(0L, PluginUpdateService.rateLimitResetEpochMillis(headers(Map.of("X-RateLimit-Remaining", "0"))));
    }

    private static HttpHeaders headers(Map<String, String> values) {
        return HttpHeaders.of(values.entrySet().stream().collect(java.util.stream.Collectors.toMap(
                Map.Entry::getKey, entry -> java.util.List.of(entry.getValue()))), (name, value) -> true);
    }

    private static void assertInvalidCatalogue(String json) {
        try {
            PluginUpdateService.parseCatalog(json);
            fail("Expected invalid plugin catalogue to fail");
        } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("catalogue"));
        }
    }
}
