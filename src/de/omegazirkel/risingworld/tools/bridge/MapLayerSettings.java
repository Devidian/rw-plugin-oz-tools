package de.omegazirkel.risingworld.tools.bridge;

import java.io.IOException;
import java.nio.file.Path;
import java.util.*;
import java.util.function.BooleanSupplier;
import de.omegazirkel.risingworld.OZTools;
import de.omegazirkel.risingworld.tools.settings.*;
import net.risingworld.api.objects.Player;

/** World-scoped switches in the registering plugin's existing settings document. */
public final class MapLayerSettings {
    private static final String PREFIX = "registeredMapLayers.";
    private final Path file;
    private final String prefix;
    private Set<String> disabled = Set.of();
    private boolean readable;

    MapLayerSettings(Path file, String source) {
        this.file = file.toAbsolutePath().normalize();
        prefix = PREFIX + segment(source) + ".";
        reload();
    }

    // IDs allow dots but JSON paths use dots as separators. A tilde cannot occur in an ID.
    private static String segment(String id) { return id.replace('.', '~'); }

    boolean enabled(String layer) {
        return readable && !disabled.contains(segment(layer));
    }

    private boolean reload() {
        Set<String> previous = disabled;
        boolean wasReadable = readable;
        try {
            Set<String> next = new HashSet<>();
            JsonSettingsFile.loadFlat(file).forEach((key, value) -> {
                if (key.startsWith(prefix) && !Boolean.parseBoolean(value)) next.add(key.substring(prefix.length()));
            });
            disabled = Set.copyOf(next);
            readable = true;
        } catch (IOException | RuntimeException failure) {
            readable = false;
            OZTools.logger().warn("Could not read map layer settings from " + file.getFileName());
        }
        return wasReadable != readable || !previous.equals(disabled);
    }

    public static void settingsChanged(Path changed) {
        Path path = changed.toAbsolutePath().normalize();
        for (var source : MapLayers.sources()) {
            var settings = source.settings;
            if (settings.file.equals(path) && settings.reload()) source.invalidate();
        }
    }

    public static boolean isLayerEntry(AdminSettingsEntry entry) {
        return entry.getKey().startsWith(PREFIX);
    }

    public static List<AdminSettingsEntry> entries(String plugin, Player admin, String title, String description) {
        if (admin == null || !admin.isAdmin()) return List.of();
        List<AdminSettingsEntry> rows = new ArrayList<>();
        for (var source : MapLayers.sources()) {
            if (!plugin.equals(source.pluginLabel())) continue;
            try {
                if (source.settings.reload()) source.invalidate();
                for (var layer : source.catalog(admin)) {
                    if (rows.isEmpty()) rows.add(AdminSettingsEntry.group("registeredMapLayers", title, description));
                    rows.add(source.settings.entry(source, layer, admin::isAdmin));
                }
            } catch (RuntimeException | LinkageError failure) {
                OZTools.logger().warn("Cannot list registered map layers for " + source.id() + ": " + failure);
            }
        }
        return rows;
    }

    AdminSettingsEntry entry(MapLayers.Source source, MapLayers.Layer layer, BooleanSupplier admin) {
        String key = prefix + segment(layer.id());
        return new AdminSettingsEntry(key, layer.label(), "", Boolean.toString(enabled(layer.id())), "true",
                AdminSettingsType.BOOLEAN, false, value -> {
                    if (!admin.getAsBoolean() || !source.current(source.version()) || !readable
                            || !("true".equals(value) || "false".equals(value))) return false;
                    if (!SettingsFileEditor.writeValue(file, key, value)) return false;
                    if (reload()) source.invalidate();
                    return readable && enabled(layer.id()) == Boolean.parseBoolean(value);
                });
    }
}
