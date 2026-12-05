package de.omegazirkel.risingworld.tools;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.function.Function;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.risingworld.api.Server;
import net.risingworld.api.definitions.Definitions;

/** Export the native identifiers and localized names used by Manager selectors. */
final class GameDefinitionExport {
    static final String FEATURE = "gameDefinitionsV1";
    static final int FORMAT_VERSION = 1;

    JsonObject handle(JsonObject request) {
        String category = string(request, "category");
        String action = string(request, "action");
        if ((!category.equals("items") && !category.equals("npcs") && !category.equals("clothing"))
                || (!action.equals("metadata") && !action.equals("get"))) {
            return error("invalid_request");
        }
        String version = Server.getVersion() + "+build." + Server.getBuild();
        if (action.equals("get") && (!version.equals(string(request, "gameVersion"))
                || !validFormat(request.get("formatVersion")))) {
            return error("definitions_changed");
        }
        JsonArray definitions = collect(category);
        String hash = fingerprint(definitions);
        if (action.equals("get") && !hash.equals(string(request, "fingerprint"))) {
            return error("definitions_changed");
        }
        JsonObject result = new JsonObject();
        result.addProperty("gameVersion", version);
        result.addProperty("category", category);
        result.addProperty("formatVersion", FORMAT_VERSION);
        // Native item, NPC and clothing records can be synchronized by plugins. Only the
        // exact exported projection is shared across servers with this build.
        result.addProperty("scope", "global");
        result.addProperty("fingerprint", hash);
        if (action.equals("get")) result.add("definitions", definitions);
        return result;
    }

    private static JsonArray collect(String category) {
        List<JsonObject> entries = new ArrayList<>();
        if (category.equals("items")) {
            for (var definition : Definitions.getAllItemDefinitions()) {
                if (definition != null) entries.add(entry(definition.name, definition::getLocalizedName));
            }
        } else if (category.equals("npcs")) {
            for (var definition : Definitions.getAllNpcDefinitions()) {
                if (definition != null) entries.add(entry(definition.name, definition::getLocalizedName));
            }
        } else {
            for (var definition : Definitions.getAllClothingDefinitions()) {
                if (definition != null) entries.add(entry(definition.name, definition::getLocalizedName));
            }
        }
        return orderedDefinitions(entries);
    }

    static JsonArray orderedDefinitions(List<JsonObject> entries) {
        if (entries.isEmpty()) throw new IllegalStateException("Native definitions are unavailable");
        JsonArray result = new JsonArray();
        var seen = new HashSet<String>();
        entries.stream().sorted(Comparator.comparing(entry -> string(entry, "id"))).forEach(entry -> {
            String id = string(entry, "id");
            if (id.isBlank() || !seen.add(id)) throw new IllegalStateException("Invalid native definition identifier");
            result.add(entry);
        });
        return result;
    }

    static JsonObject entry(String id, Function<String, String> localize) {
        JsonObject result = new JsonObject();
        JsonObject translations = new JsonObject();
        addTranslation(translations, "en", localize.apply("en"));
        addTranslation(translations, "de", localize.apply("de"));
        result.addProperty("id", id);
        result.addProperty("name", translations.has("en") ? translations.get("en").getAsString() : id);
        if (!translations.isEmpty()) result.add("localizedNames", translations);
        return result;
    }

    private static void addTranslation(JsonObject translations, String language, String value) {
        if (value != null && !value.isBlank() && !value.toLowerCase(java.util.Locale.ROOT).startsWith("null_")
                && !value.startsWith("<missing")) translations.addProperty(language, value.trim());
    }

    static String fingerprint(JsonArray definitions) {
        try {
            byte[] data = definitions.toString().getBytes(StandardCharsets.UTF_8);
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }

    private static String string(JsonObject object, String key) {
        JsonElement element = object.get(key);
        return element != null && element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()
                ? element.getAsString() : "";
    }

    private static boolean validFormat(JsonElement version) {
        return version != null && version.isJsonPrimitive() && version.getAsJsonPrimitive().isNumber()
                && version.getAsDouble() == FORMAT_VERSION;
    }

    private static JsonObject error(String code) {
        JsonObject result = new JsonObject();
        result.addProperty("error", code);
        return result;
    }
}
