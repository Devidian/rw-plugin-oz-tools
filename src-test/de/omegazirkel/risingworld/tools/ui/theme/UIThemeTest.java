package de.omegazirkel.risingworld.tools.ui.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class UIThemeTest {
    @Test
    public void installsDefaultWithoutOverwritingAdministratorChanges() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-default");
        UITheme.initialize(directory, "oz-default");
        Path file = directory.resolve("themes/oz-default/theme.json");
        assertTrue(Files.isRegularFile(file));
        Files.writeString(file, "{\"colors\":{\"text.primary\":\"#12345678\"}}");
        UITheme.initialize(directory, "oz-default");
        assertEquals(0x12345678, UITheme.color("text.primary", 0));
        assertEquals("{\"colors\":{\"text.primary\":\"#12345678\"}}", Files.readString(file));
    }

    @Test
    public void debugThemeOverridesEveryDefaultRoleAndPreservesLocalEdits() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-debug");
        UITheme.initialize(directory, "oz-debug");
        assertTrue(UITheme.available().contains("oz-debug"));

        Path debugFile = directory.resolve("themes/oz-debug/theme.json");
        JsonObject defaults = JsonParser.parseString(Files.readString(directory.resolve("themes/oz-default/theme.json")))
                .getAsJsonObject().getAsJsonObject("colors");
        JsonObject debug = JsonParser.parseString(Files.readString(debugFile))
                .getAsJsonObject().getAsJsonObject("colors");
        assertEquals(defaults.keySet(), debug.keySet());
        assertTrue(defaults.keySet().size() > 50);
        for (String role : defaults.keySet()) {
            assertNotEquals("Unchanged debug color for " + role, defaults.get(role), debug.get(role));
            int expected = (int) Long.parseLong(debug.get(role).getAsString().substring(1), 16);
            assertEquals("Debug color for " + role, expected, UITheme.color(role, ~expected));
        }

        String customized = "{\"colors\":{\"text.primary\":\"#12345678\"}}";
        Files.writeString(debugFile, customized);
        UITheme.initialize(directory, "oz-debug");
        assertEquals(customized, Files.readString(debugFile));
        assertEquals(0x12345678, UITheme.color("text.primary", 0));
    }

    @Test
    public void publishesChangedColorsToListenersAndRetiresTheSubscription() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-listener");
        UITheme.initialize(directory, "oz-default");
        int originalColor = UITheme.color("wallet.hud.amount", 0);
        java.util.List<Integer> observed = new java.util.ArrayList<>();
        Runnable remove = UITheme.registerChangeListener(() -> observed.add(UITheme.color("wallet.hud.amount", 0)));
        try {
            UITheme.load("oz-debug");
            int debugColor = UITheme.color("wallet.hud.amount", 0);
            assertNotEquals(originalColor, debugColor);
            UITheme.load("oz-debug");
            UITheme.load("oz-default");
            assertEquals(java.util.List.of(debugColor, originalColor), observed);
        } finally {
            remove.run();
        }
        UITheme.load("oz-debug");
        assertEquals(2, observed.size());
    }

    @Test
    public void partialThemesUsePerPropertyFallbacksAndDiscoverDirectories() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-partial");
        Path theme = Files.createDirectories(directory.resolve("themes/custom"));
        Files.writeString(theme.resolve("theme.json"), """
                {"colors": {"valid": "#ABCDEF", "alpha": "#12345678", "invalid": "#bad"}}
                """);
        UITheme.initialize(directory, "custom");
        assertTrue(UITheme.available().contains("custom"));
        assertEquals(0xABCDEFFF, UITheme.color("valid", 0));
        assertEquals(0x12345678, UITheme.color("alpha", 0));
        assertEquals(0x98765432, UITheme.color("invalid", 0x98765432));
        assertEquals(0x11223344, UITheme.color("missing", 0x11223344));
    }

    @Test
    public void malformedAndEscapingThemesFallBack() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-invalid");
        Path theme = Files.createDirectories(directory.resolve("themes/custom"));
        Files.writeString(theme.resolve("theme.json"), "{invalid");
        UITheme.initialize(directory, "custom");
        assertEquals(42, UITheme.color("valid", 42));
        UITheme.load("../outside");
        assertEquals(42, UITheme.color("valid", 42));
    }
    @Test
    public void imagePathsCannotEscapeThemeDirectory() throws Exception {
        Path directory = Files.createTempDirectory("ui-theme-image");
        Path theme = Files.createDirectories(directory.resolve("themes/custom"));
        Path image = Files.writeString(theme.resolve("inside.png"), "image");
        Path outside = Files.writeString(directory.resolve("outside.png"), "image");
        Files.createSymbolicLink(theme.resolve("escape.png"), outside);
        Files.writeString(theme.resolve("theme.json"), """
                {"images":{"inside":"inside.png", "traversal":"../../outside.png",
                           "symlink":"escape.png", "missing":"missing.png", "absolute":%s}}
                """.formatted(new com.google.gson.JsonPrimitive(image.toAbsolutePath().toString())));
        UITheme.initialize(directory, "custom");
        assertEquals(image.toRealPath(), UITheme.imagePath("inside"));
        assertNull(UITheme.imagePath("traversal"));
        assertNull(UITheme.imagePath("symlink"));
        assertNull(UITheme.imagePath("missing"));
        assertNull(UITheme.imagePath("absolute"));
    }

}
