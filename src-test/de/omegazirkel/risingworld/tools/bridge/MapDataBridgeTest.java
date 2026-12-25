package de.omegazirkel.risingworld.tools.bridge;

import static org.junit.Assert.*;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.ReadOnlyBufferException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.After;
import org.junit.Test;

import de.omegazirkel.risingworld.tools.bridge.MapDataBridge.Provider;
import de.omegazirkel.risingworld.tools.bridge.MapDataBridge.SatelliteVersion;
import de.omegazirkel.risingworld.tools.bridge.MapDataBridge.TerrainChunk;
import de.omegazirkel.risingworld.tools.bridge.MapDataBridge.TerrainVersion;

public class MapDataBridgeTest {
    @After public void clear() {
        MapDataBridge.clear();
    }

    @Test public void leasesAreExclusiveAndStaleHandlesCannotAffectReplacements() {
        assertFalse(MapDataBridge.isAvailable());
        assertTrue(MapDataBridge.acquire().isEmpty());

        var registration = MapDataBridge.register(new StubProvider(), () -> false);
        assertTrue(MapDataBridge.isAvailable());
        assertThrows(IllegalStateException.class, () -> MapDataBridge.register(new StubProvider(), () -> false));

        var first = MapDataBridge.acquire().orElseThrow();
        assertTrue(MapDataBridge.acquire().isEmpty());
        first.close();
        var next = MapDataBridge.acquire().orElseThrow();
        first.close();
        assertTrue(next.isCurrent());
        assertThrows(IllegalStateException.class, () -> first.pollTerrain(1));

        registration.close();
        assertFalse(next.isCurrent());
        assertFalse(MapDataBridge.isAvailable());
        try (var replacement = MapDataBridge.register(new StubProvider(), () -> false);
                var session = MapDataBridge.acquire().orElseThrow()) {
            registration.close();
            next.close();
            assertTrue(session.isCurrent());
        }
    }

    @Test public void verifiesBoundsAndGameThreadBeforeEnteringProvider() throws Exception {
        var mainThread = new AtomicBoolean(true);
        var provider = new StubProvider();
        try (var registration = MapDataBridge.register(provider, mainThread::get);
                var session = MapDataBridge.acquire().orElseThrow()) {
            assertThrows(IllegalStateException.class, () -> session.pollTerrain(1));
            assertThrows(IllegalStateException.class, () -> session.readTerrain(0, 0));
            assertThrows(IllegalStateException.class, () -> session.pollSatellite(1));
            assertThrows(IllegalStateException.class, () -> session.findSatellite(0, 0));
            assertThrows(IllegalStateException.class, () -> session.readSatellite(new SatelliteVersion(0, 0, 64, 1, 1)));
            assertThrows(IllegalStateException.class, () -> session.acknowledgeTerrain(new TerrainVersion(0, 0, 1, "h")));
            assertThrows(IllegalStateException.class, () -> session.acknowledgeSatellite(new SatelliteVersion(0, 0, 64, 1, 1)));
            mainThread.set(false);
            assertThrows(IllegalArgumentException.class, () -> session.pollTerrain(0));
            assertThrows(IllegalArgumentException.class, () -> session.pollSatellite(MapDataBridge.MAX_BATCH_SIZE + 1));
            assertTrue(session.pollTerrain(MapDataBridge.MAX_BATCH_SIZE).isEmpty());

            var height = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putFloat(10.5f).flip();
            provider.chunks.add(new TerrainChunk(1, new TerrainVersion(-1, 0, 1, "h"), height,
                    ByteBuffer.wrap(new byte[] { 1 }), null, null));
            var page = session.pollTerrain(1);
            provider.chunks.clear();
            assertThrows(UnsupportedOperationException.class, page::clear);
            var chunk = page.getFirst();
            assertEquals(10.5f, chunk.heights().getFloat(), 0f);
            assertEquals(0, chunk.heights().position());
            assertThrows(ReadOnlyBufferException.class, () -> chunk.textures().put(0, (byte) 2));
            assertThrows(ReadOnlyBufferException.class,
                    () -> session.readSatellite(new SatelliteVersion(0, 0, 64, 1, 1)).orElseThrow().put((byte) 2));
        }
    }

    @Test public void registrationCloseDrainsInFlightRead() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var provider = new StubProvider() {
            @Override public List<TerrainChunk> pollTerrain(int limit) {
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new AssertionError("Reader timed out");
                } catch (InterruptedException ex) {
                    Thread.currentThread().interrupt();
                    throw new AssertionError(ex);
                }
                return List.of();
            }
        };
        try (var registration = MapDataBridge.register(provider, () -> false);
                var session = MapDataBridge.acquire().orElseThrow();
                var executor = Executors.newFixedThreadPool(2)) {
            var read = executor.submit(() -> session.pollTerrain(1));
            try {
                assertTrue(entered.await(5, TimeUnit.SECONDS));
                var close = executor.submit(registration::close);
                assertThrows(java.util.concurrent.TimeoutException.class, () -> close.get(100, TimeUnit.MILLISECONDS));
                release.countDown();
                assertEquals(List.of(), read.get(5, TimeUnit.SECONDS));
                close.get(5, TimeUnit.SECONDS);
                assertFalse(session.isCurrent());
                assertThrows(IllegalStateException.class, () -> session.pollTerrain(1));
            } finally {
                release.countDown();
            }
        }
    }

    private static class StubProvider implements Provider {
        final List<TerrainChunk> chunks = new ArrayList<>();

        @Override public List<TerrainChunk> pollTerrain(int limit) { return chunks; }
        @Override public Optional<TerrainChunk> readTerrain(int x, int z) { return Optional.empty(); }
        @Override public List<SatelliteVersion> pollSatellite(int limit) { return List.of(); }
        @Override public Optional<SatelliteVersion> findSatellite(int x, int z) { return Optional.empty(); }
        @Override public Optional<ByteBuffer> readSatellite(SatelliteVersion version) {
            return Optional.of(ByteBuffer.wrap(new byte[] { 1 }));
        }
        @Override public boolean acknowledgeTerrain(TerrainVersion version) { return false; }
        @Override public boolean acknowledgeSatellite(SatelliteVersion version) { return false; }
    }
}
