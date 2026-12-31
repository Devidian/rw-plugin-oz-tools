package de.omegazirkel.risingworld.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import org.junit.Test;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

public class GameConnectorRequestsTest {
    private static final String FEATURE = "exampleV1";
    private static final String ID = "10c1e39e-a048-4fd8-86f3-9377bc21c558";
    private final List<Runnable> queued = new ArrayList<>();
    private final List<String> responses = new ArrayList<>();
    private final AtomicBoolean connected = new AtomicBoolean(true);
    private final GameConnectorRequests requests = new GameConnectorRequests(
            new ServerThreadDispatcher(() -> false, queued::add, error -> { throw new AssertionError(error); }));

    @Test public void correlatesHandlerResultAfterServerDispatch() {
        requests.register(FEATURE, Function.identity());
        receive();
        assertTrue(responses.isEmpty());
        queued.removeFirst().run();
        JsonObject response = response();
        assertEquals(ID, response.get("requestId").getAsString());
        assertEquals(FEATURE, response.get("feature").getAsString());
        assertEquals("list", response.getAsJsonObject("data").get("action").getAsString());
    }

    @Test public void dropsRequestsAndQueuedWorkWhenSessionIsNoLongerAuthenticated() {
        requests.register(FEATURE, data -> { throw new AssertionError("Unexpected handler execution"); });
        receive();
        connected.set(false);
        receive();
        assertEquals(1, queued.size());
        queued.removeFirst().run();
        assertTrue(responses.isEmpty());
    }

    @Test public void rejectsQueuedRequestsAfterFeatureWithdrawal() {
        Function<JsonObject, JsonObject> handler = data -> { throw new AssertionError("Unexpected handler execution"); };
        requests.register(FEATURE, handler);
        receive();
        requests.unregister(FEATURE, handler);
        queued.removeFirst().run();
        assertEquals("unsupported", response().get("error").getAsString());
        assertFalse(response().has("data"));
    }

    @Test public void boundsResponseAndQueueSize() {
        requests.register(FEATURE, data -> {
            JsonObject large = new JsonObject();
            large.addProperty("value", "x".repeat(1024 * 1024));
            return large;
        });
        for (int i = 0; i < 17; i++) receive();
        assertEquals(16, queued.size());
        assertEquals("busy", response().get("error").getAsString());
        queued.removeFirst().run();
        assertEquals("response_too_large", response().get("error").getAsString());
        assertFalse(response().has("data"));
    }

    @Test public void documentLimitsRequireExplicitRegistrationAndExpireOnClose() {
        JsonObject request = new JsonObject();
        request.addProperty("feature", FEATURE);
        assertFalse(requests.acceptsDocument(request));
        Function<JsonObject, JsonObject> document = data -> {
            data.addProperty("content", "x".repeat(1024 * 1024));
            return data;
        };
        requests.register(FEATURE, document, true);
        assertTrue(requests.acceptsDocument(request));
        receive();
        queued.removeFirst().run();
        assertTrue(response().has("data"));
        requests.unregister(FEATURE, document);
        assertFalse(requests.acceptsDocument(request));
    }

    @Test public void keepsDocumentWorkBoundedUntilSerializationAndDropsDisconnectedResponses() {
        List<Runnable> worker = new ArrayList<>();
        var dispatch = new GameConnectorRequests(new ServerThreadDispatcher(() -> false, queued::add,
                error -> { throw new AssertionError(error); }), worker::add);
        dispatch.register(FEATURE, Function.identity(), true);
        for (int i = 0; i < 16; i++) receive(dispatch);
        queued.forEach(Runnable::run);
        assertEquals(16, worker.size());
        receive(dispatch);
        assertEquals("busy", response().get("error").getAsString());
        connected.set(false);
        worker.forEach(Runnable::run);
        assertEquals(1, responses.size());
    }

    private void receive() {
        receive(requests);
    }

    private void receive(GameConnectorRequests requests) {
        JsonObject request = new JsonObject();
        request.addProperty("requestId", ID);
        request.addProperty("feature", FEATURE);
        request.addProperty("schemaVersion", 1);
        JsonObject data = new JsonObject();
        data.addProperty("action", "list");
        request.add("data", data);
        requests.receive(request, connected::get, responses::add);
    }

    private JsonObject response() {
        return JsonParser.parseString(responses.getLast()).getAsJsonObject();
    }
}
