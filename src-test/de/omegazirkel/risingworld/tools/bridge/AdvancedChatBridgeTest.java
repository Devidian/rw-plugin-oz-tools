package de.omegazirkel.risingworld.tools.bridge;

import static de.omegazirkel.risingworld.tools.bridge.AdvancedChatBridge.*;
import static org.junit.Assert.*;
import java.util.*;
import org.junit.*;
import net.risingworld.api.Plugin;

public class AdvancedChatBridgeTest {
    private static class Owner extends Plugin {
        public void onEnable() {}
        public void onDisable() {}
    }

    private final Plugin ac = new Owner(), client = new Owner();
    private final List<Message> messages = new ArrayList<>();
    private final List<String> sent = new ArrayList<>();

    private void configure(boolean priority) {
        assertTrue(install(ac, priority, Map.of("single", "#", "double", "##"),
                Map.of("single", "📡"), messages::add, event -> false));
    }

    @After public void cleanup() { clear(); }

    @Test public void reloadAndRemovalInvalidateHandlesAndRetainLongerReservations() {
        assertFalse(priority());
        assertTrue(register(client, "single", "#", "Network", "S", (p,t) -> sent.add(t)));
        assertFalse(register(ac, "foreign", "#", "Other", "F", (p,t) -> true));
        configure(false);
        assertFalse(active("single"));
        configure(true);
        assertNull(match("##secret"));
        assertTrue(reserved("##secret"));
        var first = match("#hello");
        assertTrue(first.outgoing().test(null, "hello"));
        uninstall(ac);
        assertFalse(priority());
        configure(true);
        assertFalse(first.outgoing().test(null, "stale"));
        var second = match("#hello");
        unregister(client);
        assertFalse(second.outgoing().test(null, "stale"));
        assertNull(match("#hello"));
        assertEquals(List.of("hello"), sent);
    }

    @Test public void groupAndDynamicOriginAreIndependentOfDisplayName() {
        configure(true);
        assertTrue(register(client, "single", "#", "Chat", "S", (p,t) -> true, "group"));
        assertTrue(register(client, "double", "##", "Select", "D", (p,t) -> true, "group"));
        assertFalse(active("single"));
        activateGroup(client, "group");
        assertEquals("Select", match("##12").name());
        assertTrue(send("Alice", "hello", "#", null, "#123"));
        assertTrue(sendToChannel("single", "Alice", "hello", "📡 [12]", null, p -> false));
        assertEquals("📡", messages.get(0).indicator());
        assertEquals("📡 [12]", messages.get(1).indicator());
        assertFalse(messages.get(1).audience().test(null));
        install(ac, true, Map.of("single","#","double","!","local","!"), Map.of(), messages::add, e -> false);
        assertFalse(active("single"));
        assertFalse(active("double"));
    }

    @Test public void unavailableAndUnknownNeverRenderPublicly() throws Exception {
        configure(true);
        assertTrue(register(client, "single", "#", "Chat", "S", (p,t) -> true, () -> false));
        assertFalse(skipNative("single", null));
        List<AuditEvent> events = new ArrayList<>();
        try (var handle = EventBridge.register(events::add)) {
            assertFalse(send("Alice", "secret", "#other", null, null));
            assertEquals("chat.prefix.unknown", events.getFirst().code());
            assertFalse(events.getFirst().message().resolve("en").contains("secret"));
        }
        assertTrue(messages.isEmpty());
    }

    @Test public void nativeOwnershipAcrossCombinationsAndPriorityChanges() {
        Plugin other = new Owner();
        for (int mask = 0; mask < 4; mask++) {
            clear();
            if ((mask & 1) != 0) register(client, "discord", "§", "Discord", "D", (p,t) -> true);
            if ((mask & 2) != 0) register(other, "gi", "#", "Network", "G", (p,t) -> true);
            assertFalse(priority());
            for (boolean priority : List.of(false, true, false)) {
                install(ac, priority, Map.of("discord", "§", "gi", "#"), Map.of(), messages::add, e -> false);
                assertEquals(priority && (mask & 1) != 0, skipNative("discord", null));
                assertEquals(priority && (mask & 2) != 0, skipNative("gi", null));
                assertEquals(priority && (mask & 1) != 0, match("§text") != null);
                assertEquals(priority && (mask & 2) != 0, match("#text") != null);
            }
            install(ac, false, Map.of(), Map.of(), messages::add, e -> true);
            assertTrue(skipNative("discord", null));
            assertTrue(skipNative("gi", null));
            uninstall(ac);
            assertFalse(skipNative("discord", null));
            assertFalse(skipNative("gi", null));
        }
    }
}
