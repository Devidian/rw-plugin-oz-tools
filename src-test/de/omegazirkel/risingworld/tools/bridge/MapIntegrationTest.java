package de.omegazirkel.risingworld.tools.bridge;

import static org.junit.Assert.*;
import java.io.IOException;
import java.util.Map;
import org.junit.Test;

public class MapIntegrationTest {
    @Test public void tileReadsRequireCurrentGenerationAndWorker() throws Exception {
        Runnable stop = MapTileBridge.register(path -> new byte[]{1}, () -> true);
        Object old = MapTileBridge.identity();
        try {
            assertThrows(IllegalStateException.class, () -> MapTileBridge.read(old, "metadata.json"));
        } finally { stop.run(); }
        Runnable next = MapTileBridge.register(path -> new byte[]{2}, () -> false);
        try {
            stop.run();
            assertThrows(IOException.class, () -> MapTileBridge.read(old, "metadata.json"));
            assertArrayEquals(new byte[]{2}, MapTileBridge.read(MapTileBridge.identity(), "8/-1/0.png"));
        } finally { next.run(); }
        assertNull(MapTileBridge.identity());
    }

    @Test public void setupRejectsMissingActorAndStaleUnregister() {
        Runnable first = MapSetupBridge.register("test", Map::of, (p,a) -> true);
        first.run();
        Runnable stop = MapSetupBridge.register("test", () -> Map.of("version","2"), (p,a) -> true);
        try {
            first.run();
            assertEquals("2", MapSetupBridge.state("test").get("version"));
            assertFalse(MapSetupBridge.apply("test", null, MapSetupBridge.Action.HTTP));
        } finally { stop.run(); }
        assertTrue(MapSetupBridge.state("test").isEmpty());
    }
}
