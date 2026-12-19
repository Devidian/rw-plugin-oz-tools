package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.*;
import org.junit.Test;

public class InventoryShortcutLayoutTest {
    @Test
    public void shortensRegisteredPrefixesOnlyForDisplay() {
        for (String name : new String[]{"Inventory Utils", "Factions", "Events", "Stargate", "Mail"}) {
            for (String prefix : new String[]{"OZ - ", "OZ ", "OZ", ""}) {
                var item = MenuItem.iconKey("OZ - " + name, "icon", prefix + name, player -> {});
                assertEquals(name, InventoryOverlayPanel.compactPluginLabel(item.getLabel()));
                assertEquals("OZ - " + name, item.getPluginName());
                assertEquals(prefix + name, item.getLabel());
            }
        }
        assertEquals("OZONE", InventoryOverlayPanel.compactPluginLabel("OZONE"));
        assertEquals("OZ", InventoryOverlayPanel.compactPluginLabel("OZ"));
    }

    @Test
    public void switchesAtFifteenOrWhenLabelsWouldWrap() {
        for (int height : new int[]{1080, 1440, 2160}) {
            int width = height * 16 / 9;
            for (boolean labels : new boolean[]{false, true}) {
                assertEquals(0, InventoryShortcutLayout.measure(0, labels, width, height).rows());
                assertTrue(InventoryShortcutLayout.measure(1, labels, width, height, true).above());
                assertFalse(InventoryShortcutLayout.measure(1, labels, width, height).above());
                assertFalse(InventoryShortcutLayout.measure(12, labels, width, height).above());
                assertEquals(labels, InventoryShortcutLayout.measure(14, labels, width, height).above());
                for (int count : new int[]{15, 16, 18, 30, 60}) {
                    var layout = InventoryShortcutLayout.measure(count, labels, width, height);
                    assertTrue(layout.above());
                    assertEquals(Math.ceilDiv(count, labels ? 12 : 17), layout.rows());
                    assertEquals(layout.rows() >= (labels ? 3 : 4), layout.scroll());
                }
            }
        }
    }

    @Test
    public void accountsForAspectRatioMarginsAndLimitedHeight() {
        assertTrue(InventoryShortcutLayout.measure(14, false, 1440, 1080).above());
        assertFalse(InventoryShortcutLayout.measure(14, true, 3440, 1440).above());
        assertTrue(InventoryShortcutLayout.measure(14, true, 1280, 720).above());
        assertTrue(InventoryShortcutLayout.measure(50, true, 1280, 720).scroll());
        assertTrue(InventoryShortcutLayout.measure(15, false, 0, 0).scroll());
    }
}
