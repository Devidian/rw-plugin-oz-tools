package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;

import java.util.List;

import org.junit.Test;

import com.google.gson.JsonObject;

public class GameDefinitionExportTest {
    @Test public void fingerprintsCanonicalProjectionAndIsolatesChanges() {
        var apple = GameDefinitionExport.entry("apple", lang -> lang.equals("de") ? "Apfel" : "Apple");
        var shark = GameDefinitionExport.entry("shark", lang -> lang.equals("de") ? "Hai" : "Shark");
        var changed = GameDefinitionExport.entry("shark", lang -> lang.equals("de") ? "Weißer Hai" : "Shark");
        assertEquals(hash(apple, shark), hash(shark, apple));
        assertNotEquals(hash(apple, shark), hash(apple, changed));
    }

    @Test public void fallsBackToNativeIdentifierWhenTranslationsAreMissing() {
        var result = GameDefinitionExport.entry("shark", lang -> "NULL_shark");
        assertEquals("shark", result.get("id").getAsString());
        assertEquals("shark", result.get("name").getAsString());
        assertFalse(result.has("localizedNames"));
    }

    @Test(expected = IllegalStateException.class)
    public void rejectsDuplicateNativeIdentifiers() {
        var item = GameDefinitionExport.entry("apple", lang -> "Apple");
        hash(item, item);
    }

    private static String hash(JsonObject... entries) {
        return GameDefinitionExport.fingerprint(GameDefinitionExport.orderedDefinitions(List.of(entries)));
    }
}
