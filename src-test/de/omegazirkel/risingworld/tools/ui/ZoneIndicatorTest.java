package de.omegazirkel.risingworld.tools.ui;

import org.junit.Test;
import static org.junit.Assert.*;

public class ZoneIndicatorTest {
    @Test
    public void onlyZoneIconsMoveToTheOptionalHost() {
        for (String zone : new String[]{"sale", "shop", "marketplace", "prison"}) {
            assertTrue(SharedIndicatorPanel.isZone(new SharedIndicator(zone, "zone-" + zone + "-indicator")));
        }
        assertFalse(SharedIndicatorPanel.isZone(new SharedIndicator("Mail", "oz-mail")));
        assertFalse(SharedIndicatorPanel.isZone(new SharedIndicator("Events", "zone-events")));
    }
}
