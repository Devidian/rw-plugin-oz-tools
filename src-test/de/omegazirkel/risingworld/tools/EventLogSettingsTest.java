package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;

import org.junit.Test;

import de.omegazirkel.risingworld.tools.bridge.AuditEvent;
import de.omegazirkel.risingworld.tools.bridge.EventBridge;
import de.omegazirkel.risingworld.tools.bridge.EventMessage;
import de.omegazirkel.risingworld.tools.settings.EventLogSettings;
import de.omegazirkel.risingworld.tools.settings.JsonSettingsFile;

public class EventLogSettingsTest {
    @Test
    public void switchesPersistIndependentlyAndOnlyGateTheirOwnEvent() throws Exception {
        var world = Files.createTempDirectory("oz-event-settings").resolve("settings.world.json");
        var settings = new EventLogSettings("claim", "claim.created");
        var entries = settings.entries(world);
        assertTrue(entries.getFirst().isGroup());
        assertEquals("true", entries.get(1).getValue());
        assertTrue(entries.get(1).write("false"));
        assertTrue(entries.get(2).write("true"));
        assertEquals("false", settings.entries(world).get(1).getValue());

        var received = new ArrayList<AuditEvent>();
        try (var registration = EventBridge.register(received::add)) {
            assertFalse(settings.publish("claim", () -> { throw new AssertionError("Disabled event was created"); }));
            assertTrue(settings.publish("claim.created", () -> sample("claim.created")));
            assertEquals(1, received.size());
            assertEquals("claim.created", received.getFirst().code());

            var reopened = new EventLogSettings("claim", "claim.created");
            reopened.load(JsonSettingsFile.loadFlat(world)::get);
            assertFalse(reopened.publish("claim", () -> sample("claim")));
            assertTrue(entries.get(1).write("true"));
            assertTrue(settings.publish("claim", () -> sample("claim")));
            assertEquals(2, received.size());
        }
    }

    private static AuditEvent sample(String code) {
        return new AuditEvent(null, null, EventMessage.literal("Event"), Instant.EPOCH, code, "test", "default");
    }
}
