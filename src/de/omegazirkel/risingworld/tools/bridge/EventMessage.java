package de.omegazirkel.risingworld.tools.bridge;

import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import de.omegazirkel.risingworld.tools.I18n;

/** An origin-owned translation key with literal replacements, or user-authored text. */
public final class EventMessage {
    private final I18n catalog;
    private final String value;
    private final Map<String, EventMessage> arguments;
    private final Pattern placeholders;

    private EventMessage(I18n catalog, String value, Map<String, EventMessage> arguments) {
        this.catalog = catalog;
        this.value = Objects.requireNonNull(value);
        this.arguments = Map.copyOf(arguments);
        if (this.arguments.containsKey("")) throw new IllegalArgumentException("Empty event placeholder");
        this.placeholders = this.arguments.isEmpty() ? null : Pattern.compile(this.arguments.keySet().stream()
                .sorted(Comparator.comparingInt(String::length).reversed())
                .map(Pattern::quote)
                .collect(Collectors.joining("|")));
    }

    public static EventMessage literal(String value) {
        return new EventMessage(null, value, Map.of());
    }

    public static EventMessage localized(I18n catalog, String key, Map<String, String> arguments) {
        var messages = new HashMap<String, EventMessage>();
        arguments.forEach((placeholder, text) -> messages.put(placeholder, literal(text)));
        return localizedWithMessages(catalog, key, messages);
    }

    /** Resolves nested arguments in the same language as the containing message. */
    public static EventMessage localizedWithMessages(I18n catalog, String key, Map<String, EventMessage> arguments) {
        return new EventMessage(Objects.requireNonNull(catalog), key, arguments);
    }

    public String resolve(String language) {
        String text = catalog == null ? value : catalog.get(value, language);
        if (placeholders == null) return text;
        return placeholders.matcher(text)
                .replaceAll(match -> Matcher.quoteReplacement(arguments.get(match.group()).resolve(language)));
    }
}
