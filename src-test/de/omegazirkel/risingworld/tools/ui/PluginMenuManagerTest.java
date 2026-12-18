package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import org.junit.Test;

public class PluginMenuManagerTest {
    @Test
    public void hidingShortcutsKeepsPermittedSubmenuItemsAvailable() {
        String pluginName = "Shortcut visibility test";
        var permitted = MenuItem.iconKey(pluginName, "test", "Permitted", player -> {});
        var restricted = MenuItem.iconKey(pluginName, "test", "Restricted", player -> {}, player -> false);
        PluginShortcutVisibility.register(pluginName, player -> false);
        try {
            assertFalse(permitted.isVisible(null));
            assertTrue(permitted.isAvailable(null));
            assertFalse(restricted.isAvailable(null));
        } finally {
            PluginShortcutVisibility.unregister(pluginName);
        }
    }

    @Test
    public void dispatchesOnlyTheFirstCallbackForOneMenuDisplay() {
        AtomicInteger calls = new AtomicInteger();

        var once = PluginMenuManager.once(ignored -> calls.incrementAndGet());
        once.onCall(0);
        once.onCall(0);

        assertEquals(1, calls.get());
    }
}
