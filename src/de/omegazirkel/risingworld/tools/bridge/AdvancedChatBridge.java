package de.omegazirkel.risingworld.tools.bridge;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiPredicate;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.risingworld.api.Plugin;
import net.risingworld.api.events.player.PlayerChatEvent;
import net.risingworld.api.objects.Player;

/** Optional in-process routing. Registrations survive a renderer reload, never an owner unload. */
public final class AdvancedChatBridge {
    private AdvancedChatBridge() {}

    public record Message(String sender, String text, String prefix, String indicator, String color,
            Predicate<Player> audience, Player gameSender) {
        public Message(String sender, String text, String prefix, String indicator, String color,
                Predicate<Player> audience) {
            this(sender, text, prefix, indicator, color, audience, null);
        }
    }
    public record Channel(String key, String prefix, String name, String indicator,
            BiPredicate<Player, String> outgoing) {}
    private record Provider(Plugin owner, boolean priority, Map<String,String> prefixes,
            Map<String,String> indicators, Consumer<Message> renderer, Predicate<PlayerChatEvent> exclusive) {}
    private record Registration(Plugin owner, Channel channel, BooleanSupplier ready, String group) {}
    private static Provider provider;
    private static final Map<String,Registration> registrations = new LinkedHashMap<>();
    private static final Map<Plugin,Set<String>> groups = new IdentityHashMap<>();

    public static synchronized boolean install(Plugin owner, boolean priority, Map<String,String> prefixes,
            Map<String,String> indicators, Consumer<Message> renderer, Predicate<PlayerChatEvent> exclusive) {
        if (provider != null && provider.owner != owner) return false;
        provider = new Provider(Objects.requireNonNull(owner), priority, Map.copyOf(prefixes),
                Map.copyOf(indicators), Objects.requireNonNull(renderer), Objects.requireNonNull(exclusive));
        return true;
    }

    public static synchronized void uninstall(Plugin owner) {
        if (provider != null && provider.owner == owner) provider = null;
    }

    public static synchronized void clear() {
        provider = null;
        registrations.clear();
        groups.clear();
    }

    public static synchronized boolean priority() { return provider != null && provider.priority; }

    public static boolean register(Plugin owner, String key, String prefix, String name, String indicator,
            BiPredicate<Player,String> outgoing) {
        return register(owner, key, prefix, name, indicator, outgoing, () -> true, null);
    }

    public static boolean register(Plugin owner, String key, String prefix, String name, String indicator,
            BiPredicate<Player,String> outgoing, BooleanSupplier ready) {
        return register(owner, key, prefix, name, indicator, outgoing, ready, null);
    }

    public static boolean register(Plugin owner, String key, String prefix, String name, String indicator,
            BiPredicate<Player,String> outgoing, String group) {
        return register(owner, key, prefix, name, indicator, outgoing, () -> true, group);
    }

    private static synchronized boolean register(Plugin owner, String key, String prefix, String name,
            String indicator, BiPredicate<Player,String> outgoing, BooleanSupplier ready, String group) {
        if (owner == null || key == null || key.isBlank() || prefix == null || prefix.isBlank()
                || name == null || name.isBlank() || outgoing == null || ready == null) return false;
        Registration existing = registrations.get(key);
        if (existing != null && existing.owner != owner) return false;
        String effective = provider == null ? prefix : provider.prefixes.getOrDefault(key, prefix);
        for (String other : registrations.keySet())
            if (!key.equals(other) && effective.equals(prefix(other))) return false;
        registrations.put(key, new Registration(owner, new Channel(key, prefix, name, indicator, outgoing), ready, group));
        return true;
    }

    public static synchronized void activateGroup(Plugin owner, String group) {
        groups.computeIfAbsent(owner, ignored -> new HashSet<>()).add(group);
    }

    public static synchronized void unregister(Plugin owner) {
        registrations.values().removeIf(r -> r.owner == owner);
        groups.remove(owner);
        uninstall(owner);
    }

    public static synchronized String prefix(String key) {
        Registration r = registrations.get(key);
        String fallback = r == null ? null : r.channel.prefix;
        return provider == null ? fallback : provider.prefixes.getOrDefault(key, fallback);
    }

    public static synchronized String indicator(String key) {
        Registration r = registrations.get(key);
        String fallback = r == null ? null : r.channel.indicator;
        return provider == null ? fallback : provider.indicators.getOrDefault(key, fallback);
    }

    private static boolean unique(String key) {
        String value = prefix(key);
        if (value == null || value.isBlank()) return false;
        for (String other : provider.prefixes.keySet())
            if (!key.equals(other) && value.equals(prefix(other))) return false;
        for (String other : registrations.keySet()) {
            if (other.equals(key)) break;
            if (value.equals(prefix(other))) return false;
        }
        return true;
    }

    public static synchronized boolean active(String key) {
        Registration r = registrations.get(key);
        if (!priority() || r == null || !unique(key)) return false;
        if (r.group != null) {
            if (!groups.getOrDefault(r.owner, Set.of()).contains(r.group)) return false;
            for (Registration member : registrations.values())
                if (member.owner == r.owner && r.group.equals(member.group) && !unique(member.channel.key)) return false;
        }
        try { return r.ready.getAsBoolean(); }
        catch (RuntimeException | LinkageError unavailable) { return false; }
    }

    public static synchronized boolean skipNative(String key, PlayerChatEvent event) {
        if (provider == null) return false;
        try { return active(key) || provider.exclusive.test(event); }
        catch (RuntimeException | LinkageError unavailable) { return true; }
    }

    public static synchronized Channel channel(String key) {
        if (!active(key)) return null;
        Registration r = registrations.get(key);
        Provider snapshot = provider;
        return new Channel(key, prefix(key), r.channel.name, indicator(key), (player, text) -> {
            synchronized (AdvancedChatBridge.class) {
                if (provider != snapshot || registrations.get(key) != r || !active(key)) return false;
                return r.channel.outgoing.test(player, text);
            }
        });
    }

    private static String longest(String raw) {
        if (!priority() || raw == null) return null;
        String best = null;
        Set<String> keys = new LinkedHashSet<>(registrations.keySet());
        keys.addAll(provider.prefixes.keySet());
        for (String key : keys) {
            if (key.equals("local") || key.equals("faction")) continue;
            String value = prefix(key);
            if (value != null && !value.isBlank() && raw.startsWith(value)
                    && (best == null || value.length() > prefix(best).length())) best = key;
        }
        return best;
    }

    public static synchronized String reservedPrefix(String raw) {
        String key = longest(raw);
        return key == null ? null : prefix(key);
    }

    /** A live game identity is used only during synchronous presentation, never for transport. */
    public static synchronized boolean sendFromPlayer(String key, Player sender, String text, String color,
            Predicate<Player> audience) {
        Channel channel = channel(key);
        if (channel == null) return false;
        provider.renderer.accept(new Message(sender.getName(), text, channel.prefix, channel.indicator,
                color, Objects.requireNonNull(audience), sender));
        return true;
    }

    public static synchronized boolean sendToChannel(String key, String sender, String text, String indicator,
            String color, Predicate<Player> audience) {
        Channel channel = channel(key);
        if (channel == null) return false;
        provider.renderer.accept(new Message(sender, text, channel.prefix,
                indicator == null ? channel.indicator : indicator, color, Objects.requireNonNull(audience)));
        return true;
    }

    public static synchronized boolean reserved(String raw) { return longest(raw) != null; }

    public static synchronized Channel match(String raw) {
        String key = longest(raw);
        return key == null ? null : channel(key);
    }

    public static void reportUnknownPrefix() {
        EventBridge.publish(() -> AuditEvent.create(null, EventMessage.literal("Unregistered chat prefix"),
                "chat.prefix.unknown", "OZTools", "chat"));
    }

    public static boolean send(String sender, String text, String prefix, String indicator, String color) {
        return send(sender, text, prefix, indicator, color, player -> true);
    }

    public static synchronized boolean send(String sender, String text, String prefix, String indicator,
            String color, Predicate<Player> audience) {
        if (prefix != null) {
            Channel channel = match(prefix);
            if (channel == null || !channel.prefix.equals(prefix)) {
                reportUnknownPrefix();
                return false;
            }
            if (indicator == null) indicator = channel.indicator;
        }
        if (provider == null) return false;
        provider.renderer.accept(new Message(sender, text, prefix, indicator, color, Objects.requireNonNull(audience)));
        return true;
    }
}
