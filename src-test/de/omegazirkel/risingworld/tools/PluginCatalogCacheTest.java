package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.*;
import java.nio.file.Files;
import java.sql.DriverManager;
import java.util.ArrayList;
import org.junit.Test;

public class PluginCatalogCacheTest {
    private static final String BUNDLE = """
            {"schemaVersion":1,"plugins":[{"name":"Tools","repository":"Devidian/rw-plugin-oz-tools",
            "directory":"OZTools"}],"externalPlugins":[]}
            """;
    private static final String REMOTE = BUNDLE.replace("Tools", "InventoryUtils");

    @Test public void cacheSurvivesReopenButNotBundleReplacementOrCorruption() throws Exception {
        var file = Files.createTempFile("catalog", ".db");
        var warnings = new ArrayList<String>();
        try {
            try (var db = DriverManager.getConnection("jdbc:sqlite:" + file)) {
                var store = new PluginUpdateStore(db);
                assertTrue(PluginUpdateService.startupCatalog(store, BUNDLE, warnings::add).containsKey("Tools"));
                store.saveCatalog(BUNDLE, REMOTE);
            }
            try (var db = DriverManager.getConnection("jdbc:sqlite:" + file)) {
                var store = new PluginUpdateStore(db);
                assertTrue(PluginUpdateService.startupCatalog(store, BUNDLE, warnings::add).containsKey("InventoryUtils"));
                assertTrue(PluginUpdateService.startupCatalog(store, BUNDLE + " ", warnings::add).containsKey("Tools"));
                assertTrue(warnings.isEmpty());
                store.saveCatalog(BUNDLE, "{");
                assertTrue(PluginUpdateService.startupCatalog(store, BUNDLE, warnings::add).containsKey("Tools"));
                assertEquals(1, warnings.size());
                store.saveCatalog(BUNDLE, " ".repeat(65536) + REMOTE);
                assertTrue(PluginUpdateService.startupCatalog(store, BUNDLE, warnings::add).containsKey("Tools"));
            }
        } finally { Files.deleteIfExists(file); }
    }
}
