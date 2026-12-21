package de.omegazirkel.risingworld.tools.bridge;

import static de.omegazirkel.risingworld.tools.bridge.MapLayers.*;
import static org.junit.Assert.*;
import java.util.List;
import org.junit.*;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

public class MapLayersTest {
    @Rule public org.junit.rules.TemporaryFolder temp = new org.junit.rules.TemporaryFolder();
    private class Owner extends Plugin {
        @Override public String getPath() { return temp.getRoot().toString(); }
        @Override public String getDescription(String key) { return "Test"; }
        public void onEnable() {}
        public void onDisable() {}
    }
    private final Provider fixture = new Provider() {
        public List<Layer> layers(Player viewer) { return List.of(new Layer("mine", "Mine", null)); }
        public List<Element> elements(Player v, String layer, Viewport viewport) { return List.of(); }
    };
    @After public void cleanup() { clear(); }

    @Test public void isolationAndReloadWithoutMap() {
        var owner = new Owner();
        var first = register(owner, "claims", fixture);
        long version = first.version();
        assertTrue(first.current(version));
        assertThrows(IllegalStateException.class, () -> register(new Owner(), "claims", fixture));
        first.invalidate();
        assertFalse(first.current(version));
        var replacement = register(owner, "claims", fixture);
        first.close();
        assertFalse(first.current(first.version()));
        assertEquals(List.of(replacement), sources());
        clear();
        assertFalse(replacement.current(replacement.version()));
        assertTrue(sources().isEmpty());
    }

    @Test public void switchesPersistAndBlockStaleRequests() throws Exception {
        var owner = new Owner();
        var file = de.omegazirkel.risingworld.tools.settings.JsonSettingsFile.worldSettingsFile(owner.getPath());
        java.nio.file.Files.writeString(file, "{\"other\":[1,2]}");
        var calls = new java.util.ArrayList<String>();
        var provider = new Provider() {
            public List<Layer> layers(Player viewer) {
                return List.of(new Layer("mine", "Mine", null), new Layer("other", "Other", null));
            }
            public List<Element> elements(Player viewer, String layer, Viewport view) { calls.add(layer); return List.of(); }
            public void activate(Player viewer, String layer, String id) { calls.add(id); }
        };
        var source = register(owner, "sample", provider);
        var layer = source.catalog(null).getFirst();
        assertEquals(2, source.provider().layers(null).size());
        var entry = source.settings.entry(source, layer, () -> true);
        assertEquals("true", entry.getDefaultValue());
        long before = source.version();
        assertFalse(source.settings.entry(source, layer, () -> false).write("false"));
        assertTrue(entry.write("false"));
        assertFalse(source.current(before));
        assertEquals("other", source.provider().layers(null).getFirst().id());
        source.provider().elements(null, "mine", null);
        source.provider().activate(null, "mine", "stale");
        assertTrue(calls.isEmpty());
        var replacement = register(owner, "sample", provider);
        assertFalse(entry.write("true"));
        assertEquals(1, replacement.provider().layers(null).size());
        assertEquals(2, replacement.catalog(null).size());
        assertTrue(replacement.settings.entry(replacement, layer, () -> true).write("true"));
        assertEquals(2, replacement.provider().layers(null).size());
        assertEquals(2, com.google.gson.JsonParser.parseString(java.nio.file.Files.readString(file))
                .getAsJsonObject().getAsJsonArray("other").size());
    }

    @Test public void safeDefaultsAndInvalidInputs() {
        assertEquals(Visibility.EXPLORED_ONLY, fixture.layers(null).getFirst().visibility());
        assertThrows(IllegalArgumentException.class, () -> new Layer("a:b", "Bad", null));
        assertThrows(IllegalArgumentException.class, () -> new Point(Double.NaN, 0));
        assertThrows(IllegalArgumentException.class, () -> new Rectangle(1, 2, 1, 3));
        assertThrows(IllegalArgumentException.class, () -> new Viewport(0, 0, 0, 1, 1));
    }
}
