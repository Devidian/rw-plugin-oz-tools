package de.omegazirkel.risingworld.tools.bridge;

import java.time.Instant;
import java.util.Objects;

import net.risingworld.api.objects.Player;

/** An occurrence with a server-local player snapshot and producer-owned presentation. */
public record AuditEvent(Integer playerId, String playerName, EventMessage message, Instant timestamp,
        String code, String plugin, String channel) {

    public AuditEvent {
        if (playerId != null && playerId <= 0) throw new IllegalArgumentException("Invalid player database ID");
        if (playerId == null) playerName = null;
        message = Objects.requireNonNull(message);
        timestamp = Objects.requireNonNull(timestamp);
        code = required(code);
        plugin = required(plugin);
        channel = channel == null || channel.isBlank() ? "default" : channel.strip();
    }

    public static AuditEvent create(Player player, EventMessage message, String code, String plugin, String channel) {
        return new AuditEvent(player == null ? null : player.getDbID(),
                player == null ? null : player.getName(), message, Instant.now(), code, plugin, channel);
    }

    private static String required(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Missing event code or origin");
        return value.strip();
    }
}
