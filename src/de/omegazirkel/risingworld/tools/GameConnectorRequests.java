package de.omegazirkel.risingworld.tools;

import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import de.omegazirkel.risingworld.OZTools;

/** Bounded requests from the authenticated Manager connection to server-thread handlers. */
final class GameConnectorRequests {
    static final int DOCUMENT_BYTES = 4 * 1024 * 1024;
    static final int MAX_REQUEST_BYTES = 128 * 1024;
    private static final int MAX_RESPONSE_BYTES = 1024 * 1024;
    private static final int MAX_PENDING = 16;
    private record Handler(Function<JsonObject, JsonObject> action, boolean document) {}
    private final ConcurrentHashMap<String, Handler> handlers = new ConcurrentHashMap<>();
    private final AtomicInteger pending = new AtomicInteger();
    private final ServerThreadDispatcher dispatcher;

    private final java.util.concurrent.Executor documents;

    GameConnectorRequests(ServerThreadDispatcher dispatcher) {
        this(dispatcher, Runnable::run);
    }

    GameConnectorRequests(ServerThreadDispatcher dispatcher, java.util.concurrent.Executor documents) {
        this.documents = documents;
        this.dispatcher = dispatcher;
    }

    void register(String feature, Function<JsonObject, JsonObject> handler) {
        register(feature, handler, false);
    }

    boolean acceptsDocument(JsonObject request) {
        Handler handler = handlers.get(string(request, "feature"));
        return handler != null && handler.document();
    }

    void register(String feature, Function<JsonObject, JsonObject> handler, boolean document) {
        if (handlers.putIfAbsent(feature, new Handler(handler, document)) != null) {
            throw new IllegalStateException("Game connector request feature already registered");
        }
    }

    void unregister(String feature, Function<JsonObject, JsonObject> handler) {
        handlers.computeIfPresent(feature, (key, value) -> value.action() == handler ? null : value);
    }

    void receive(JsonObject message, BooleanSupplier currentSession, Consumer<String> send) {
        if (!currentSession.getAsBoolean()) return;
        String id = string(message, "requestId");
        String feature = string(message, "feature");
        if (!id.matches("[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}")
                || !feature.matches("[a-z][A-Za-z0-9]{0,63}")) return;
        JsonObject response = new JsonObject();
        response.addProperty("type", "connector.response");
        response.addProperty("schemaVersion", 1);
        response.addProperty("requestId", id);
        response.addProperty("feature", feature);
        JsonElement version = message.get("schemaVersion");
        JsonElement data = message.get("data");
        if (version == null || !version.isJsonPrimitive() || !version.getAsJsonPrimitive().isNumber()
                || version.getAsDouble() != 1 || data == null || !data.isJsonObject()) {
            respond(response, "invalid_request", currentSession, send);
            return;
        }
        Handler handler = handlers.get(feature);
        if (handler == null) {
            respond(response, "unsupported", currentSession, send);
            return;
        }
        if (pending.incrementAndGet() > MAX_PENDING) {
            pending.decrementAndGet();
            respond(response, "busy", currentSession, send);
            return;
        }
        if (!dispatcher.dispatch(() -> {
            boolean transferred = false;
            try {
                if (!currentSession.getAsBoolean()) return;
                if (handlers.get(feature) != handler) {
                    respond(response, "unsupported", currentSession, send);
                    return;
                }
                JsonObject result = handler.action().apply(data.getAsJsonObject());
                if (result == null) throw new IllegalStateException("Missing response");
                response.add("data", result);
                if (handler.document()) {
                    documents.execute(() -> {
                        try {
                            if (handlers.get(feature) == handler)
                                respond(response, null, currentSession, send, DOCUMENT_BYTES);
                        } finally {
                            pending.decrementAndGet();
                        }
                    });
                    transferred = true;
                } else {
                    respond(response, null, currentSession, send);
                }
            } catch (RuntimeException | LinkageError ex) {
                OZTools.logger().warn("Game connector handler failed: " + feature);
                respond(response, "internal_error", currentSession, send);
            } finally {
                if (!transferred) pending.decrementAndGet();
            }
        })) {
            pending.decrementAndGet();
            respond(response, "busy", currentSession, send);
        }
    }

    private static void respond(JsonObject response, String error, BooleanSupplier currentSession, Consumer<String> send) {
        respond(response, error, currentSession, send, MAX_RESPONSE_BYTES);
    }

    private static void respond(JsonObject response, String error, BooleanSupplier currentSession,
            Consumer<String> send, int limit) {
        if (!currentSession.getAsBoolean()) return;
        if (error != null) {
            response.remove("data");
            response.addProperty("error", error);
        }
        String frame = response.toString();
        if (frame.getBytes(StandardCharsets.UTF_8).length > limit) {
            response.remove("data");
            response.addProperty("error", "response_too_large");
            frame = response.toString();
        }
        send.accept(frame);
    }

    private static String string(JsonObject object, String key) {
        JsonElement value = object.get(key);
        return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                ? value.getAsString() : "";
    }
}
