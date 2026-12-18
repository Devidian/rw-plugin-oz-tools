package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

import com.google.gson.JsonParser;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import de.omegazirkel.risingworld.tools.settings.AdminSettingsEntry;
import de.omegazirkel.risingworld.tools.settings.AdminSettingsType;
import de.omegazirkel.risingworld.tools.settings.JsonSettingsFile;
import de.omegazirkel.risingworld.tools.settings.SettingsFileEditor;

public class AdminPluginSettingsPanelTest {
    @Test public void colorInputAndNativePickerUseHexRgb() {
        var entry = new AdminSettingsEntry("color", "", "", "", "", AdminSettingsType.COLOR, false, null);
        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, ""));
        assertFalse(AdminPluginSettingsPanel.isValidValue(new AdminSettingsEntry("required", "", "", "#aaa",
                "#fff", AdminSettingsType.COLOR, false, null), ""));
        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, "#aB0"));
        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, "#ABCdef"));
        assertFalse(AdminPluginSettingsPanel.isValidValue(entry, "<color=#fff>"));
        assertEquals(0xAABB00FF, AdminPluginSettingsPanel.pickerRgba("#aB0"));
        for (String hex : new String[] {"#FF0000", "#00ABCD", "#000000", "#FFFFFF"}) {
            assertEquals(hex, AdminPluginSettingsPanel.pickerHex(AdminPluginSettingsPanel.pickerRgba(hex)));
        }
        assertEquals(0xAABB00, AdminPluginSettingsPanel.rgb("#aB0"));
        assertEquals("#AABB00", AdminPluginSettingsPanel.pickerHex(0xAABB00FF));
    }

    @Rule
    public TemporaryFolder temp = new TemporaryFolder();

    @Test
    public void acceptsFiniteDecimalValuesOnly() {
        AdminSettingsEntry entry = new AdminSettingsEntry("factor", "Factor", "", "1.0", "1.0",
                AdminSettingsType.DECIMAL, false, null);

        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, "0.25"));
        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, "-1.5e2"));
        assertFalse(AdminPluginSettingsPanel.isValidValue(entry, "not-a-number"));
        assertFalse(AdminPluginSettingsPanel.isValidValue(entry, "NaN"));
        assertFalse(AdminPluginSettingsPanel.isValidValue(entry, "Infinity"));
    }

    @Test
    public void textLimitCountsMarkupAndProtectsAgainstTruncatedValues() {
        AdminSettingsEntry entry = new AdminSettingsEntry("message", "Message", "", "", "",
                AdminSettingsType.TEXT, false, null);
        String markup = "<size=22>Grüße 🐉</size>\n";
        String atLimit = markup + "x".repeat(AdminPluginSettingsPanel.TEXT_LIMIT - markup.length());

        assertTrue(AdminPluginSettingsPanel.isValidValue(entry, atLimit));
        assertFalse(AdminPluginSettingsPanel.isValidValue(entry, atLimit + "x"));
        assertFalse(AdminPluginSettingsPanel.sameText(atLimit, atLimit.substring(0, 4000)));
        assertTrue(AdminPluginSettingsPanel.sameText("first\r\nsecond", "first\nsecond"));
    }

    @Test
    public void savesFullMultilineRichTextInJsonAlongsideExistingValues() throws Exception {
        Path file = temp.getRoot().toPath().resolve("settings.test.json");
        Files.writeString(file, """
                {"kept":["007","080"],"nested":{"exact":"0012"},"message":"old"}
                """);
        var before = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        String message = " <size=21>Grüße 🐉</size>\r\n<size=12>第二行</size>\n".repeat(220);

        assertTrue(SettingsFileEditor.writeValue(file, "message", message));
        assertEquals(Map.of("message", message, "kept", "007,080", "nested.exact", "0012"),
                JsonSettingsFile.loadFlat(file));
        var after = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        assertEquals(before.get("kept"), after.get("kept"));
        assertEquals(before.get("nested"), after.get("nested"));
        assertTrue(SettingsFileEditor.writeValue(file, "message", "0007"));
        assertEquals("0007", JsonSettingsFile.loadFlat(file).get("message"));
    }
}
