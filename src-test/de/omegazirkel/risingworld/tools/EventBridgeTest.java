package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.*;

import java.nio.file.Files;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Map;

import org.junit.Test;

import de.omegazirkel.risingworld.tools.bridge.AuditEvent;
import de.omegazirkel.risingworld.tools.bridge.EventBridge;
import de.omegazirkel.risingworld.tools.bridge.EventMessage;

public class EventBridgeTest {

    @Test
    public void dropsWithoutProviderAndIsolatesFailuresAcrossReload() throws Exception {
        var event = new AuditEvent(null, null, EventMessage.literal("Sample"), Instant.EPOCH, "test", "example", " ");
        var received = new ArrayList<AuditEvent>();
        assertEquals("default", event.channel());
        assertFalse(EventBridge.publish(event));
        assertFalse(EventBridge.publish(() -> { throw new AssertionError("must not build without provider"); }));
        try (var failure = EventBridge.register(ignored -> { throw new IllegalStateException("provider failed"); })) {
            assertFalse(EventBridge.publish(event));
        }
        var oldRegistration = EventBridge.register(received::add);
        oldRegistration.close();
        try (var current = EventBridge.register(received::add)) {
            oldRegistration.close();
            assertFalse(EventBridge.publish(() -> { throw new IllegalArgumentException("invalid event"); }));
            assertTrue(EventBridge.publish(() -> event));
            assertEquals(java.util.List.of(event), received);
        }
        assertFalse(EventBridge.publish(event));
    }

    @Test
    public void resolvesProducerTranslationsWithoutReinterpretingArgumentText() throws Exception {
        var directory = Files.createTempDirectory("oz-event-i18n");
        var i18nDirectory = Files.createDirectory(directory.resolve("i18n"));
        Files.writeString(i18nDirectory.resolve("en.json"), "{\"test\":\"Hello {player} {greeting}\",\"greeting\":\"friend\"}");
        Files.writeString(i18nDirectory.resolve("de.json"), "{\"test\":\"Hallo {player} {greeting}\",\"greeting\":\"Freund\"}");
        I18n i18n = I18n.getInstance("event-bridge-test");
        var load = I18n.class.getDeclaredMethod("loadLanguageData", String.class);
        load.setAccessible(true);
        load.invoke(i18n, directory.toString());

        var message = EventMessage.localizedWithMessages(i18n, "test", Map.of(
                "{player}", EventMessage.literal("$1{greeting}"),
                "{greeting}", EventMessage.localized(i18n, "greeting", Map.of())));
        assertEquals("Hello $1{greeting} friend", message.resolve("en"));
        assertEquals("Hallo $1{greeting} Freund", message.resolve("de"));
    }
}
