package de.omegazirkel.risingworld.tools.bridge;

import java.io.IOException;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;

/** One world-scoped read-only publication. Each registration has a fresh identity. */
public final class MapTileBridge {
    private MapTileBridge() {}
    @FunctionalInterface public interface Provider {
        byte[] read(String path) throws IOException;
    }
    private record Source(Provider provider, BooleanSupplier gameThread, Object identity) {}
    private static final AtomicReference<Source> CURRENT = new AtomicReference<>();

    public static Runnable register(Provider provider, BooleanSupplier gameThread) {
        Source source = new Source(Objects.requireNonNull(provider), Objects.requireNonNull(gameThread), new Object());
        if (!CURRENT.compareAndSet(null, source)) throw new IllegalStateException("Duplicate tile provider");
        return () -> CURRENT.compareAndSet(source, null);
    }

    public static Object identity() {
        Source source = CURRENT.get();
        return source == null ? null : source.identity();
    }

    public static byte[] read(Object identity, String path) throws IOException {
        Source source = CURRENT.get();
        if (source == null || source.identity() != identity) throw new IOException("Tile provider unavailable");
        if (source.gameThread().getAsBoolean()) throw new IllegalStateException("Tile read on game thread");
        byte[] bytes = source.provider().read(path);
        if (CURRENT.get() != source) throw new IOException("Tile source changed");
        return bytes;
    }
}
