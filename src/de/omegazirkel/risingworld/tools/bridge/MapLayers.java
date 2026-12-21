package de.omegazirkel.risingworld.tools.bridge;

import java.util.*;
import de.omegazirkel.risingworld.tools.settings.JsonSettingsFile;
import net.risingworld.api.Plugin;
import net.risingworld.api.objects.Player;

/** Optional game-thread contract. Providers never need the OZ Map plugin or its classes. */
public final class MapLayers {
    private MapLayers() {}
    public enum Visibility { EXPLORED_ONLY, ALWAYS_VISIBLE }

    public record Layer(String id, String label, Visibility visibility) {
        public Layer {
            checkId(id);
            if (label == null || label.isBlank()) throw new IllegalArgumentException("Empty layer label");
            if (visibility == null) visibility = Visibility.EXPLORED_ONLY;
        }
    }

    /** World blocks, positive Z north. Minimum inclusive, maximum exclusive. */
    public record Viewport(double minX, double minZ, double maxX, double maxZ, float zoom) {
        public Viewport {
            finite(minX, minZ, maxX, maxZ, zoom);
            if (minX >= maxX || minZ >= maxZ || zoom <= 0) throw new IllegalArgumentException("Invalid viewport");
        }
    }

    public sealed interface Geometry permits Point, Chunk, Rectangle {}
    public record Point(double x, double z) implements Geometry {
        public Point { finite(x, z); }
    }
    public record Chunk(int x, int z) implements Geometry {}
    public record Rectangle(double x, double z, double oppositeX, double oppositeZ) implements Geometry {
        public Rectangle {
            finite(x, z, oppositeX, oppositeZ);
            if (x == oppositeX || z == oppositeZ) throw new IllegalArgumentException("Empty rectangle");
        }
    }

    /** RGBA is 0xRRGGBBAA. icon is an optional Tools asset key. */
    public record Element(String id, Geometry geometry, int rgba, String icon, String tooltip, boolean interactive) {
        public Element {
            if (id == null || id.isBlank() || id.length() > 160) throw new IllegalArgumentException("Invalid element ID");
            Objects.requireNonNull(geometry);
            tooltip = Objects.requireNonNullElse(tooltip, "");
        }
    }

    public interface Provider {
        /** Return only layers available to this viewer, with localized labels. */
        List<Layer> layers(Player viewer);
        /** Override when the viewer-specific list can omit registered layers. Metadata only. */
        default List<Layer> registeredLayers(Player admin) { return layers(admin); }
        /** Return only authorized elements, including their viewer-specific details. */
        List<Element> elements(Player viewer, String layer, Viewport viewport);
        /** Revalidate current game rules before opening a workflow. Map has already closed. */
        default void activate(Player viewer, String layer, String element) {}
    }

    private static void checkId(String id) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9._-]{0,63}"))
            throw new IllegalArgumentException("Invalid map layer or provider ID");
    }

    private static void finite(double... values) {
        for (double value : values)
            if (!Double.isFinite(value)) throw new IllegalArgumentException("Non-finite coordinate");
    }

    private static final Map<String, Source> sources = new LinkedHashMap<>();
    private static long revision;

    /** Identity is unique per registration. A stale close cannot unregister a replacement. */
    public static final class Source implements AutoCloseable, Provider {
        private final Plugin owner;
        private final String id;
        private final Provider provider;
        final MapLayerSettings settings;
        private long version;

        private Source(Plugin owner, String id, Provider provider) {
            this.owner = Objects.requireNonNull(owner);
            this.id = id;
            this.provider = Objects.requireNonNull(provider);
            settings = new MapLayerSettings(JsonSettingsFile.worldSettingsFile(owner.getPath()), id);
            version = ++revision;
        }

        public String id() { return id; }
        public Provider provider() { return this; }
        String pluginLabel() { return owner.getDescription("name"); }
        List<Layer> catalog(Player admin) { return provider.registeredLayers(admin); }

        @Override public List<Layer> layers(Player viewer) {
            if (!current(version)) return List.of();
            return provider.layers(viewer).stream().filter(layer -> settings.enabled(layer.id())).toList();
        }

        @Override public List<Element> elements(Player viewer, String layer, Viewport viewport) {
            if (!current(version) || !settings.enabled(layer)) return List.of();
            return provider.elements(viewer, layer, viewport);
        }

        @Override public void activate(Player viewer, String layer, String element) {
            if (current(version) && settings.enabled(layer)) provider.activate(viewer, layer, element);
        }
        public long version() { return version; }
        public boolean current(long expected) { return sources.get(id) == this && version == expected; }
        public void invalidate() {
            if (sources.get(id) == this) version = ++revision;
        }
        @Override public void close() {
            if (sources.remove(id, this)) revision++;
        }
    }

    public static Source register(Plugin owner, String id, Provider provider) {
        checkId(id);
        Source existing = sources.get(id);
        if (existing != null && existing.owner != owner)
            throw new IllegalStateException("Map provider ID already in use: " + id);
        var source = new Source(owner, id, provider);
        sources.put(id, source);
        return source;
    }

    public static List<Source> sources() { return List.copyOf(sources.values()); }
    public static long revision() { return revision; }

    /** Tools shutdown only. Map reload leaves providers registered. */
    public static void clear() {
        sources.clear();
        revision++;
    }
}
