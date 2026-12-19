package de.omegazirkel.risingworld.tools.ui;

import java.util.List;
import org.junit.Test;
import static org.junit.Assert.*;

public class ZoneIndicatorTest {
    @Test
    public void upperPanelNeverIncludesZonesEvenBeforeHostRegistration() {
        var shop = new SharedIndicator("Shop", "zone-shop-indicator");
        var mail = new SharedIndicator("Mail", "oz-mail");
        assertTrue(SharedIndicatorPanel.notifications(List.of(shop)).isEmpty());
        assertEquals(List.of(mail), SharedIndicatorPanel.notifications(List.of(shop, mail)));
    }

    @Test
    public void onlyZoneIconsMoveToTheOptionalHost() {
        for (String zone : new String[]{"sale", "shop", "marketplace", "prison"}) {
            assertTrue(SharedIndicatorPanel.isZone(new SharedIndicator(zone, "zone-" + zone + "-indicator")));
        }
        assertFalse(SharedIndicatorPanel.isZone(new SharedIndicator("Mail", "oz-mail")));
        assertFalse(SharedIndicatorPanel.isZone(new SharedIndicator("Events", "zone-events")));
    }
}
