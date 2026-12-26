package de.omegazirkel.risingworld.tools.bridge;

import com.google.gson.JsonObject;
import de.omegazirkel.risingworld.OZTools;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiPredicate;
import java.util.function.Supplier;
import net.risingworld.api.objects.Player;

/** Owners expose only map-specific status and explicitly supported actions. */
public final class MapSetupBridge {
    private MapSetupBridge() {}
    public enum Action { CAPTURE, PROVIDER, PRIVATE, SATELLITE, LOCAL, DISABLED, RENDER, HTTP, HIDE, MANAGER, REVOKE, ROUTES, CONNECTOR, TEST, REPLACE }
    private static final Map<String, Entry> ENTRIES = new ConcurrentHashMap<>();
    private record Entry(Supplier<Map<String,String>> status, BiPredicate<Player,Action> handler) {}

    /** Keep Gson inside Tools because the renderer relocates its own copy. */
    public static boolean publishSample(String sample, String approval) {
        var payload = new JsonObject();
        payload.addProperty("sample", sample);
        if (!approval.isEmpty()) payload.addProperty("approval", approval);
        return OZTools.publishGameConnectorEvent("nativeMap", payload);
    }

    public static Runnable register(String owner, Supplier<Map<String,String>> status, BiPredicate<Player,Action> handler) {
        Entry entry = new Entry(status, handler);
        if (ENTRIES.putIfAbsent(owner, entry) != null) throw new IllegalStateException("Duplicate map owner " + owner);
        return () -> ENTRIES.computeIfPresent(owner, (key, current) -> current == entry ? null : current);
    }

    public static Map<String,String> state(String owner) {
        Entry entry = ENTRIES.get(owner);
        return entry == null ? Map.of() : Map.copyOf(entry.status().get());
    }

    public static boolean apply(String owner, Player player, Action action) {
        Entry entry = ENTRIES.get(owner);
        return entry != null && player != null && player.isAdmin() && entry.handler().test(player, action);
    }
}
