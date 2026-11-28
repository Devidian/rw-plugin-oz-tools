package de.omegazirkel.risingworld.tools.settings;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;

import de.omegazirkel.risingworld.tools.bridge.AuditEvent;
import de.omegazirkel.risingworld.tools.bridge.EventBridge;

/** Per-plugin event toggles backed by the owning plugin's world settings. */
public final class EventLogSettings {
    private final List<String> codes;
    private volatile Set<String> disabled = Set.of();

    public EventLogSettings(String... codes) {
        this.codes = List.of(codes);
    }

    /** Refresh after reading the owner's settings. Missing switches are enabled. */
    public synchronized void load(Function<String, String> readSetting) {
        Set<String> next = new HashSet<>();
        for (String code : codes) {
            String setting = readSetting.apply(key(code));
            if (setting != null && "false".equalsIgnoreCase(setting.strip())) next.add(code);
        }
        disabled = Set.copyOf(next);
    }

    public boolean publish(String code, Supplier<AuditEvent> eventFactory) {
        return !disabled.contains(code) && EventBridge.publish(eventFactory);
    }

    public List<AdminSettingsEntry> entries(Path settingsFile) {
        List<AdminSettingsEntry> entries = new ArrayList<>();
        entries.add(AdminSettingsEntry.group("eventLogs", "Event logs", "Choose which events this plugin reports."));
        Set<String> snapshot = disabled;
        for (String code : codes) {
            String key = key(code);
            entries.add(new AdminSettingsEntry(key, "tc.setting.eventlogs." + code + ".label", "",
                    Boolean.toString(!snapshot.contains(code)), "true", AdminSettingsType.BOOLEAN, false,
                    value -> write(settingsFile, code, value)));
        }
        return List.copyOf(entries);
    }

    private synchronized boolean write(Path settingsFile, String code, String value) {
        boolean enabled = "true".equalsIgnoreCase(value);
        if (!enabled && !"false".equalsIgnoreCase(value)) return false;
        if (!SettingsFileEditor.writeValue(settingsFile, key(code), Boolean.toString(enabled))) return false;
        Set<String> next = new HashSet<>(disabled);
        if (enabled) next.remove(code);
        else next.add(code);
        disabled = Set.copyOf(next);
        return true;
    }

    private static String key(String code) {
        return "eventLogs." + code + ".enabled";
    }
}
