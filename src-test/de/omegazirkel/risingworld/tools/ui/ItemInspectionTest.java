package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.assertEquals;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import org.junit.Test;

public class ItemInspectionTest {
    @Test
    public void preservesZeroEmptyAndUnavailableAsDistinctValues() {
        JsonObject item = new JsonObject();
        item.addProperty("status", 0);
        item.addProperty("name", "");
        item.add("modifier", JsonNull.INSTANCE);
        assertEquals("status: 0\nname: \"\"\nmodifier: unavailable", ItemInspection.describe(item, key -> key));
    }
}
