package de.omegazirkel.risingworld.tools.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class PlayerPluginSettingsOverlayTest {
    @Test
    public void calculatesEmptyFullAndPartialPagesForAllPreferences() {
        for (int pageSize : new int[]{5, 10, 15}) {
            assertEquals(1, PlayerPluginSettingsOverlay.pageCount(0, pageSize));
            assertEquals(1, PlayerPluginSettingsOverlay.pageCount(pageSize - 1, pageSize));
            assertEquals(1, PlayerPluginSettingsOverlay.pageCount(pageSize, pageSize));
            assertEquals(2, PlayerPluginSettingsOverlay.pageCount(pageSize + 1, pageSize));
            assertEquals(2, PlayerPluginSettingsOverlay.pageCount(2 * pageSize, pageSize));
        }
    }
}
