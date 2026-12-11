package de.omegazirkel.risingworld.tools.ui.theme;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import de.omegazirkel.risingworld.OZTools;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.risingworld.api.assets.TextureAsset;
import net.risingworld.api.ui.UIElement;
import net.risingworld.api.ui.style.ScaleMode;
import net.risingworld.api.ui.style.StyleKeyword;

/** Server-wide colors for shared UI. Missing or invalid values use the caller's original color. */
public final class UITheme {
    private static volatile Map<String, Integer> colors = Map.of();
    private static volatile Map<String, Path> images = Map.of();
    private static final Map<Path, TextureAsset> textures = new ConcurrentHashMap<>();
    private static final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();
    private static Path themesDirectory;

    private UITheme() { }

    public static void initialize(Path pluginDirectory, String selected) {
        themesDirectory = pluginDirectory.resolve("themes");
        installBundledTheme("oz-default");
        installBundledTheme("oz-debug");
        load(selected);
    }

    private static void installBundledTheme(String name) {
        String relativePath = name + "/theme.json";
        Path target = themesDirectory.resolve(relativePath);
        try {
            Files.createDirectories(target.getParent());
            try (InputStream source = UITheme.class.getResourceAsStream("/themes/" + relativePath)) {
                if (source == null) {
                    OZTools.logger().warn("Bundled UI theme is missing: " + name);
                    return;
                }
                try {
                    Files.copy(source, target);
                } catch (java.nio.file.FileAlreadyExistsException ignored) {
                    // Administrator changes are retained.
                }
            }
        } catch (IOException | RuntimeException ex) {
            OZTools.logger().warn("Cannot provide UI theme " + name + ": " + ex.getMessage());
        }
    }

    public static List<String> available() {
        List<String> result = new ArrayList<>();
        result.add("oz-default");
        if (themesDirectory == null) return result;
        try (var directories = Files.list(themesDirectory)) {
            directories.filter(Files::isDirectory).map(p -> p.getFileName().toString())
                    .filter(name -> !name.equals("oz-default")).sorted().forEach(result::add);
        } catch (IOException | RuntimeException ex) {
            OZTools.logger().warn("Cannot discover UI themes: " + ex.getMessage());
        }
        return result;
    }

    public static void load(String selected) {
        Map<String, Integer> loadedColors = new LinkedHashMap<>();
        Map<String, Path> loadedImages = new LinkedHashMap<>();
        if (themesDirectory != null && selected != null && !selected.isBlank()) {
            try {
                Path root = themesDirectory.toRealPath();
                Path name = Path.of(selected);
                if (name.isAbsolute() || name.getNameCount() != 1) throw new IOException("Invalid theme name");
                Path directory = root.resolve(name).normalize();
                if (!root.equals(directory.getParent())) throw new IOException("Invalid theme name");
                directory = directory.toRealPath();
                if (!directory.getParent().equals(root)) throw new IOException("Theme directory escapes themes folder");
                Path file = directory.resolve("theme.json");
                if (!file.toRealPath().startsWith(directory)) throw new IOException("Theme file escapes theme directory");
                JsonObject json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
                JsonObject palette = json.has("colors") && json.get("colors").isJsonObject()
                        ? json.getAsJsonObject("colors") : new JsonObject();
                for (var entry : palette.entrySet()) {
                    Integer color = parseColor(entry.getValue());
                    if (color != null) loadedColors.put(entry.getKey(), color);
                }
                JsonObject backgrounds = json.has("images") && json.get("images").isJsonObject()
                        ? json.getAsJsonObject("images") : new JsonObject();
                for (var entry : backgrounds.entrySet()) {
                    if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isString()) continue;
                    try {
                        Path relative = Path.of(entry.getValue().getAsString());
                        if (relative.isAbsolute()) continue;
                        Path candidate = directory.resolve(relative).normalize();
                        if (!candidate.startsWith(directory)) continue;
                        candidate = candidate.toRealPath();
                        if (candidate.startsWith(directory) && Files.isRegularFile(candidate)) {
                            loadedImages.put(entry.getKey(), candidate);
                        }
                    } catch (IOException | RuntimeException ignored) {
                        // Missing and invalid assets retain their solid-color fallback.
                    }
                }
            } catch (IOException | RuntimeException ex) {
                OZTools.logger().warn("Cannot load UI theme '" + selected + "': " + ex.getMessage());
            }
        }
        boolean changed = !colors.equals(loadedColors) || !images.equals(loadedImages);
        colors = Map.copyOf(loadedColors);
        images = Map.copyOf(loadedImages);
        if (changed) {
            for (Runnable listener : changeListeners) {
                try {
                    listener.run();
                } catch (RuntimeException | LinkageError ex) {
                    OZTools.logger().warn("UI theme change listener failed: " + ex.getMessage());
                }
            }
        }
    }

    /** Receives palette changes on the loading thread. Returns the cleanup action for plugin shutdown. */
    public static Runnable registerChangeListener(Runnable listener) {
        changeListeners.add(java.util.Objects.requireNonNull(listener));
        return () -> changeListeners.remove(listener);
    }

    private static Integer parseColor(JsonElement value) {
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) return null;
        String raw = value.getAsString();
        if (raw.startsWith("#")) raw = raw.substring(1);
        if (!raw.matches("(?i)[0-9a-f]{6}([0-9a-f]{2})?")) return null;
        if (raw.length() == 6) raw += "FF";
        return (int) Long.parseLong(raw, 16);
    }

    public static int color(String role, int fallback) {
        return colors.getOrDefault(role, fallback);
    }

    static Path imagePath(String role) {
        return images.get(role);
    }

    public static void applyBackground(UIElement element, String role, int fallback) {
        element.setBackgroundColor(color(role, fallback));
        element.style.backgroundImage.set(StyleKeyword.None);
        Path path = imagePath(role);
        if (path != null) {
            try {
                TextureAsset texture = textures.computeIfAbsent(path, p -> TextureAsset.loadFromFile(p.toString()));
                if (texture != null) {
                    element.style.backgroundImage.set(texture);
                    element.style.backgroundImageScaleMode.set(ScaleMode.ScaleAndCrop);
                }
            } catch (RuntimeException ex) {
                OZTools.logger().warn("Cannot load UI theme image '" + path + "': " + ex.getMessage());
            }
        }
        element.updateStyle();
    }
}
