package de.omegazirkel.risingworld.tools.bridge;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.sql.SQLException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** In-process access to the active world's map sources. */
public final class MapDataBridge {
    public static final int MAX_BATCH_SIZE = 100;
    private static final AtomicReference<Registration> CURRENT = new AtomicReference<>();

    private MapDataBridge() {}

    public record TerrainVersion(int chunkX, int chunkZ, long updatedAtMs, String contentHash) {}

    /** Schema 1 uses little-endian float heights and unsigned texture bytes in Z-major order. */
    public record TerrainChunk(int schemaVersion, TerrainVersion version, ByteBuffer heights,
            ByteBuffer textures, Integer biome, Integer region) {
        public TerrainChunk {
            Objects.requireNonNull(version);
            heights = heights.slice().asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN);
            textures = textures.slice().asReadOnlyBuffer();
        }

        @Override public ByteBuffer heights() {
            return heights.asReadOnlyBuffer().order(ByteOrder.LITTLE_ENDIAN);
        }

        @Override public ByteBuffer textures() {
            return textures.asReadOnlyBuffer();
        }
    }

    public record SatelliteVersion(int chunkX, int chunkZ, int resolution, long updatedAtMs, long revision) {}

    /** Implemented by the source owner. Adopted buffer storage must remain immutable. */
    public interface Provider {
        List<TerrainChunk> pollTerrain(int limit) throws SQLException;
        Optional<TerrainChunk> readTerrain(int chunkX, int chunkZ) throws SQLException;
        List<SatelliteVersion> pollSatellite(int limit) throws SQLException;
        Optional<SatelliteVersion> findSatellite(int chunkX, int chunkZ) throws SQLException;
        Optional<ByteBuffer> readSatellite(SatelliteVersion version) throws SQLException, IOException;
        boolean acknowledgeTerrain(TerrainVersion version) throws SQLException;
        boolean acknowledgeSatellite(SatelliteVersion version) throws SQLException;
    }

    public static Registration register(Provider provider, BooleanSupplier gameThread) {
        Registration registration = new Registration(Objects.requireNonNull(provider), Objects.requireNonNull(gameThread));
        if (!CURRENT.compareAndSet(null, registration)) {
            throw new IllegalStateException("A map data provider is already registered");
        }
        return registration;
    }

    public static boolean isAvailable() {
        return CURRENT.get() != null;
    }

    /** Empty when the provider is unavailable or another worker already holds the session. */
    public static Optional<Session> acquire() {
        Registration registration = CURRENT.get();
        if (registration == null || registration.session != null) return Optional.empty();
        synchronized (registration) {
            if (CURRENT.get() != registration || registration.session != null) return Optional.empty();
            registration.session = new Session(registration);
            return Optional.of(registration.session);
        }
    }

    /** Tools shutdown. Feature plugins close their own handles on disable. */
    public static void clear() {
        Registration registration = CURRENT.get();
        if (registration != null) registration.close();
    }

    public static final class Registration implements AutoCloseable {
        private Provider provider;
        private volatile BooleanSupplier gameThread;
        private volatile Session session;

        private Registration(Provider provider, BooleanSupplier gameThread) {
            this.provider = provider;
            this.gameThread = gameThread;
        }

        /** Waits for any current bounded data operation to return before invalidating the provider. */
        @Override public synchronized void close() {
            CURRENT.compareAndSet(this, null);
            session = null;
            gameThread = null;
            provider = null;
        }
    }

    public static final class Session implements AutoCloseable {
        private final Registration registration;

        private Session(Registration registration) {
            this.registration = registration;
        }

        public boolean isCurrent() {
            return registration.session == this;
        }

        /** Pending rows stay eligible until the exact version is acknowledged. */
        public List<TerrainChunk> pollTerrain(int limit) throws SQLException {
            checkLimit(limit);
            requireWorker();
            synchronized (registration) {
                return List.copyOf(provider().pollTerrain(limit));
            }
        }

        /** Reads the current terrain row, including acknowledged rows still retained by the provider. */
        public Optional<TerrainChunk> readTerrain(int chunkX, int chunkZ) throws SQLException {
            requireWorker();
            synchronized (registration) {
                return provider().readTerrain(chunkX, chunkZ);
            }
        }

        /** Poll metadata only. Read one versioned PNG at a time with readSatellite. */
        public List<SatelliteVersion> pollSatellite(int limit) throws SQLException {
            checkLimit(limit);
            requireWorker();
            synchronized (registration) {
                return List.copyOf(provider().pollSatellite(limit));
            }
        }

        /** Finds the current satellite version, including acknowledged rows. */
        public Optional<SatelliteVersion> findSatellite(int chunkX, int chunkZ) throws SQLException {
            requireWorker();
            synchronized (registration) {
                return provider().findSatellite(chunkX, chunkZ);
            }
        }

        /** Empty when the requested version was superseded or its image is unavailable. */
        public Optional<ByteBuffer> readSatellite(SatelliteVersion version) throws SQLException, IOException {
            requireWorker();
            synchronized (registration) {
                return provider().readSatellite(Objects.requireNonNull(version)).map(ByteBuffer::asReadOnlyBuffer);
            }
        }

        /** Acknowledge only after output or the work needed to reproduce it is durable. */
        public boolean acknowledgeTerrain(TerrainVersion version) throws SQLException {
            requireWorker();
            synchronized (registration) {
                return provider().acknowledgeTerrain(Objects.requireNonNull(version));
            }
        }

        /** Acknowledge only after output or the work needed to reproduce it is durable. */
        public boolean acknowledgeSatellite(SatelliteVersion version) throws SQLException {
            requireWorker();
            synchronized (registration) {
                return provider().acknowledgeSatellite(Objects.requireNonNull(version));
            }
        }

        @Override public void close() {
            synchronized (registration) {
                if (registration.session == this) registration.session = null;
            }
        }

        private void requireWorker() {
            BooleanSupplier gameThread = registration.gameThread;
            if (gameThread != null && gameThread.getAsBoolean()) {
                throw new IllegalStateException("Map data operations require a worker thread");
            }
        }

        private Provider provider() {
            if (!isCurrent()) throw new IllegalStateException("Map data session is closed");
            return registration.provider;
        }

        private static void checkLimit(int limit) {
            if (limit < 1 || limit > MAX_BATCH_SIZE) {
                throw new IllegalArgumentException("Invalid map data batch limit: " + limit);
            }
        }
    }
}
