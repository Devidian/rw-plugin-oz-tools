package de.omegazirkel.risingworld.tools;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermission;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import de.omegazirkel.risingworld.OZTools;
import net.risingworld.api.Server;
import net.risingworld.api.events.general.HttpRequestEvent;

/** Outbound-only Manager connector. Credentials are kept outside PluginSettings. */
public final class GameConnectorService implements WebSocketHandler {
    private static final String LIVE_EVENTS_FEATURE = "ozEvent";
    private static final String ADVANCED_CHAT_FEATURE = "advancedChat";
    private final OZTools plugin;
    private final PluginSettings settings;
    private final Path credentialFile;
    private final Path credentialKeyFile;
    private final byte[] credentialEncryptionKey;
    private volatile String nativeStatus = "pending";
    private volatile String nativeOffer = "";
    private final boolean webExposure;

    public boolean pluginRoutesConfigured() { return webExposure; }
    public String mapOffer() { return "external".equals(mapStatus()) ? nativeOffer : ""; }

    public String mapStatus() {
        if (!authenticated) return "offline";
        if (!featureEvents.contains("nativeMap")) return "inactive";
        return isFeatureReady("nativeMap") ? nativeStatus : "unsupported";
    }

    private final Set<String> featureEvents = ConcurrentHashMap.newKeySet();
    private final Set<String> acceptedFeatureEvents = ConcurrentHashMap.newKeySet();
    private final ConcurrentHashMap<String, Set<Runnable>> featureReadyCallbacks = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Boolean> erasureRequests = new ConcurrentHashMap<>();
    private final AtomicLong eventSequence = new AtomicLong();
    private final AtomicLong connectionEpoch = new AtomicLong();
    private final GameConnectorRequests requests;
    private final ServerThreadDispatcher dispatcher;
    private volatile WSClientEndpoint endpoint;
    private volatile String credential;
    private volatile boolean authenticated;
    private volatile boolean erasureSupported;

    public GameConnectorService(OZTools plugin, PluginSettings settings) {
        this(plugin, settings, new ServerThreadDispatcher(plugin));
    }

    public GameConnectorService(OZTools plugin, PluginSettings settings, ServerThreadDispatcher dispatcher) {
        this.plugin = plugin;
        this.webExposure = pluginWebExposureEnabled(plugin.getPath());
        this.settings = settings;
        this.dispatcher = dispatcher;
        this.requests = new GameConnectorRequests(dispatcher, task -> endpoint.executeDocumentResponse(task));
        registerRequest(GameDefinitionExport.FEATURE, new GameDefinitionExport()::handle);
        this.credentialFile = Path.of(plugin.getPath()).resolve("web.connector.credential");
        this.credentialKeyFile = credentialFile.resolveSibling("web.connector.key");
        this.credentialEncryptionKey = encryptionKey(credentialKeyFile, credentialFile);
    }

    public void start() {
        if (!settings.webUseWebsockets) return;
        if (!webExposure) {
            OZTools.logger().info("Game connector disabled: Server_WebserverExposePlugins is not enabled in server.properties");
            return;
        }
        if (credentialEncryptionKey == null) {
            OZTools.logger().warn("Game connector disabled: local credential key could not be initialized");
            return;
        }
        credential = loadCredential();
        try {
            URI uri = URI.create(settings.webWsTargetUrl);
            if (!"wss".equalsIgnoreCase(uri.getScheme())) throw new IllegalArgumentException("web.wsTargetUrl must use wss");
            endpoint = WSClientEndpoint.getInstance(uri, this);
            endpoint.init();
        } catch (RuntimeException ex) {
            OZTools.logger().warn("Game connector disabled: " + ex.getMessage());
        }
    }

    /** Server-level guard: the Manager connector is meaningful only with plugin web exposure enabled. */
    static boolean pluginWebExposureEnabled(String pluginPath) {
        if (pluginPath == null || pluginPath.isBlank()) return false;
        Path pluginDirectory=Path.of(pluginPath).toAbsolutePath().normalize();
        Path pluginsDirectory=pluginDirectory.getParent();
        Path serverDirectory=pluginsDirectory == null ? null : pluginsDirectory.getParent();
        if (serverDirectory == null) return false;
        Properties properties=new Properties();
        try (var input=Files.newInputStream(serverDirectory.resolve("server.properties"))) {
            properties.load(input);
            return "true".equalsIgnoreCase(properties.getProperty("Server_WebserverExposePlugins", "").trim());
        } catch (Exception ex) {
            return false;
        }
    }

    @Override public synchronized void onConnected(WSClientEndpoint client) {
        authenticated = false;
        long epoch = connectionEpoch.incrementAndGet();
        acceptedFeatureEvents.clear();
        eventSequence.set(0);
        if (credential == null) {
            // The socket may open before the native server has bound its port.
            dispatcher.dispatch(() -> plugin.executeDelayed(1, () -> provision(client, epoch)));
            return;
        }
        JsonObject message = new JsonObject();
        message.addProperty("schemaVersion", 1);
        message.addProperty("type", "connector.authenticate");
        message.addProperty("credential", credential);
        client.send(message.toString());
    }

    private synchronized void provision(WSClientEndpoint client, long epoch) {
        if (connectionEpoch.get() != epoch || endpoint != client || !client.isConnected()) return;
        int port = Server.getPort();
        if (port <= 0) return; // The peer will close and the connector will retry.
        JsonObject message = new JsonObject();
        message.addProperty("schemaVersion", 1);
        message.addProperty("type", "connector.provision");
        message.addProperty("gamePort", port);
        client.send(message.toString());
    }

    @Override public synchronized void onDisconnected() {
        authenticated = false;
        connectionEpoch.incrementAndGet();
        acceptedFeatureEvents.clear();
        erasureSupported = false;
    }

    @Override public void onTextMessage(String text) {
        if (text.length() > GameConnectorRequests.DOCUMENT_BYTES) return;
        int bytes = text.getBytes(StandardCharsets.UTF_8).length;
        if (bytes > GameConnectorRequests.DOCUMENT_BYTES
                || (bytes > GameConnectorRequests.MAX_REQUEST_BYTES && !authenticated)) return;
        try {
            JsonObject message = JsonParser.parseString(text).getAsJsonObject();
            String type = message.has("type") ? message.get("type").getAsString() : "";
            if (bytes > GameConnectorRequests.MAX_REQUEST_BYTES
                    && (!"connector.request".equals(type) || !requests.acceptsDocument(message))) return;
            if ("connector.nativeMap.status".equals(type) && isFeatureReady("nativeMap")
                    && message.get("schemaVersion").getAsInt() == 1) {
                String status = message.get("status").getAsString();
                if (status.matches("available|external|rejected|unreachable")) {
                    String offer = message.has("offer") ? message.get("offer").getAsString() : "";
                    nativeOffer = offer.matches("[0-9a-f]{64}") ? offer : "";
                    nativeStatus = status;
                }
                return;
            }
            if ("connector.request".equals(type)) {
                long epoch = connectionEpoch.get();
                requests.receive(message, () -> canHandleRequests(epoch), frame -> sendResponse(epoch, frame));
                return;
            }
            if ("error".equals(type)) {
                String code = message.has("code") ? message.get("code").getAsString() : "unknown";
                if (!code.matches("[a-z_]{1,64}")) code = "unknown";
                OZTools.logger().warn("Game connector request rejected: " + code);
                if ("unauthorized".equals(code) && credential != null) resetCredentialAndReconnect();
                return;
            }
            if ("connector.reset".equals(type) && message.has("schemaVersion")
                    && message.get("schemaVersion").getAsInt() == 1) {
                resetCredentialAndReconnect();
                return;
            }
            if ("connector.provisioned".equals(type) && message.has("credential")) {
                String receivedCredential = message.get("credential").getAsString();
                if (!storeCredential(receivedCredential)) return;
                credential = receivedCredential;
                if (endpoint != null) endpoint.reconnect();
                return;
            }
            if ("connector.authenticated".equals(type) && settings.webUseWebsockets && endpoint != null) {
                nativeStatus = "pending";
                authenticated = true;
                OZTools.logger().info("Game connector authenticated; negotiating features");
                sendFeatures();
                return;
            }
            if ("connector.playerErasure.completed".equals(type) && message.get("schemaVersion").getAsInt() == 1) {
                erasureRequests.replace(message.get("requestId").getAsString(), true);
                return;
            }
            if (authenticated && "connector.features.accepted".equals(type) && message.has("events")) {
                erasureSupported = message.has("playerErasure") && message.get("playerErasure").getAsBoolean();
                acceptedFeatureEvents.clear();
                for (JsonElement event : message.getAsJsonArray("events")) {
                    if (!event.isJsonPrimitive()) continue;
                    String eventName = event.getAsString();
                    if (!featureEvents.contains(eventName)) continue;
                    if ("nativeMap".equals(eventName) && (!message.has("nativeMapVersion")
                            || message.get("nativeMapVersion").getAsInt() != 1)) continue;
                    // Older Manager peers acknowledge unknown features. Require explicit support for audit data.
                    if (LIVE_EVENTS_FEATURE.equals(eventName)
                            && (!message.has("ozEventsLive") || !message.get("ozEventsLive").getAsBoolean())) continue;
                    if (ADVANCED_CHAT_FEATURE.equals(eventName) && !supportsAdvancedChat(message)) continue;
                    acceptedFeatureEvents.add(eventName);
                    Set<Runnable> callbacks = featureReadyCallbacks.get(eventName);
                    if (callbacks != null) {
                        for (Runnable callback : callbacks) callback.run();
                    }
                }
                OZTools.logger().info("Game connector features accepted: " + String.join(", ", acceptedFeatureEvents));
            }
        } catch (RuntimeException ex) {
            OZTools.logger().warn("Invalid game connector response");
        }
    }

    static boolean supportsAdvancedChat(JsonObject acknowledgement) {
        JsonElement version = acknowledgement.get("advancedChatVersion");
        return version != null && version.isJsonPrimitive() && version.getAsJsonPrimitive().isNumber()
                && "1".equals(version.getAsString());
    }

    /** The current authenticated session has explicitly accepted the registered feature. */
    public boolean isFeatureReady(String feature) {
        WSClientEndpoint connection = endpoint;
        return feature != null && settings.webUseWebsockets && authenticated && featureEvents.contains(feature)
                && acceptedFeatureEvents.contains(feature) && connection != null && connection.isConnected();
    }

    public void stop() {
        onDisconnected();
        if (endpoint != null) endpoint.shutdown();
    }

    private boolean canHandleRequests(long epoch) {
        return authenticated && connectionEpoch.get() == epoch && endpoint != null && endpoint.isConnected();
    }

    private synchronized void sendResponse(long epoch, String frame) {
        if (canHandleRequests(epoch)) endpoint.send(frame);
    }

    /** Handles a reset request received over an authenticated Manager connector session. */
    private void resetCredentialAndReconnect() {
        authenticated = false;
        connectionEpoch.incrementAndGet();
        try {
            Files.deleteIfExists(credentialFile);
            credential = null;
            acceptedFeatureEvents.clear();
            OZTools.logger().warn("Game connector credential reset requested; reprovisioning");
            if (endpoint != null) endpoint.reconnect();
        } catch (Exception ex) {
            OZTools.logger().error("Failed to reset game connector credential: " + ex.getMessage());
        }
    }

    /** Applies the shared native-route credential contract before DTO parsing. */
    public boolean authorizeRoute(HttpRequestEvent event) {
        return authorizeRoute(event, false);
    }

    public boolean authorizeRoute(HttpRequestEvent event, boolean requireCredential) {
        if (!settings.webAllowRoutes) {
            event.setResponseCode(404);
            event.setContentType("application/json; charset=utf-8");
            event.setResponseBody("{\"error\":\"not_found\"}");
            return false;
        }
        if (!requireCredential && settings.webAllowUnsecureRequests) return true;
        String header = event.getHeader("Authorization");
        String prefix = "Bearer ";
        String candidate = header != null && header.startsWith(prefix) ? header.substring(prefix.length()) : "";
        boolean authorized = credential != null && !candidate.isEmpty()
                && MessageDigest.isEqual(credential.getBytes(StandardCharsets.UTF_8), candidate.getBytes(StandardCharsets.UTF_8));
        if (authorized) return true;
        event.setResponseCode(401);
        event.setResponseHeader("WWW-Authenticate", "Bearer");
        event.setContentType("application/json; charset=utf-8");
        event.setResponseBody("{\"error\":\"unauthorized\"}");
        return false;
    }

    /**
     * Declares a supported connector event. The returned handle must be closed
     * by the owning plugin when that feature is no longer available.
     */
    public AutoCloseable registerFeature(String eventName) {
        return registerFeature(eventName, () -> { });
    }

    public AutoCloseable registerRequest(String feature, Function<JsonObject, JsonObject> handler) {
        validateFeatureName(feature);
        return registerRequest(feature, handler, false);
    }

    public AutoCloseable registerDocumentRequest(String feature, Function<JsonObject, JsonObject> handler) {
        validateFeatureName(feature);
        return registerRequest(feature, handler, true);
    }

    private AutoCloseable registerRequest(String feature, Function<JsonObject, JsonObject> handler, boolean document) {
        requests.register(feature, handler, document);
        AutoCloseable declaration = registerFeature(feature);
        return () -> {
            requests.unregister(feature, handler);
            declaration.close();
        };
    }

    /**
     * Registers a feature and invokes {@code onReady} after each authenticated
     * feature negotiation. Callbacks run on the Tools server dispatcher.
     */
    public AutoCloseable registerFeature(String eventName, Runnable onReady) {
        validateFeatureName(eventName);
        featureEvents.add(eventName);
        featureReadyCallbacks.computeIfAbsent(eventName, ignored -> ConcurrentHashMap.newKeySet()).add(onReady);
        sendFeatures();
        return () -> {
            Set<Runnable> callbacks = featureReadyCallbacks.get(eventName);
            if (callbacks != null) {
                callbacks.remove(onReady);
                if (callbacks.isEmpty()) {
                    featureReadyCallbacks.remove(eventName, callbacks);
                    featureEvents.remove(eventName);
                    if ("nativeMap".equals(eventName)) nativeStatus = "pending";
                    acceptedFeatureEvents.remove(eventName);
                }
            }
            sendFeatures();
        };
    }

    private static void validateFeatureName(String name) {
        if (name == null || !name.matches("[a-z][A-Za-z0-9]{0,63}")) {
            throw new IllegalArgumentException("Invalid game connector feature name");
        }
    }

    /** Sends a bounded payload only after the backend accepted the declared feature. */
    public synchronized boolean publishFeatureEvent(String eventName, JsonElement data) {
        if (data == null || !isFeatureReady(eventName)) return false;
        JsonObject message = new JsonObject();
        if ("nativeMap".equals(eventName)) nativeStatus = "pending";
        message.addProperty("type", "connector.event");
        message.addProperty("schemaVersion", 1);
        message.addProperty("event", eventName);
        message.addProperty("sequence", eventSequence.incrementAndGet());
        message.add("data", data);
        String payload = message.toString();
        if ((LIVE_EVENTS_FEATURE.equals(eventName) || ADVANCED_CHAT_FEATURE.equals(eventName))
                && payload.getBytes(StandardCharsets.UTF_8).length > 4096) {
            return false;
        }
        return endpoint.send(payload);
    }

    public boolean erasePlayer(String requestId, int dbId, String uid) {
        if (erasureRequests.remove(requestId, true)) return true;
        if (!erasureReady()) return false;
        erasureRequests.putIfAbsent(requestId, false);
        JsonObject data = new JsonObject();
        data.addProperty("requestId", requestId);
        data.addProperty("dbId", dbId);
        data.addProperty("uid", uid);
        publishFeatureEvent("playerErasure", data);
        return false;
    }

    public boolean erasureReady() {
        return erasureSupported && acceptedFeatureEvents.contains("playerErasure")
                && endpoint != null && endpoint.isConnected();
    }

    private synchronized void sendFeatures() {
        if (!authenticated || !settings.webUseWebsockets || endpoint == null || !endpoint.isConnected()) return;
        JsonObject message = new JsonObject();
        message.addProperty("type", "connector.features");
        message.addProperty("schemaVersion", 1);
        com.google.gson.JsonArray events = new com.google.gson.JsonArray();
        featureEvents.stream().sorted().forEach(events::add);
        message.add("events", events);
        endpoint.send(message.toString());
    }

    private String loadCredential() {
        try {
            if (!Files.exists(credentialFile)) return null;
            String value = Files.readString(credentialFile, StandardCharsets.UTF_8).trim();
            if (value.isEmpty()) return null;
            String[] parts = value.split(":", -1);
            if (parts.length != 3 || !"v1".equals(parts[0])) return null;
            byte[] iv = java.util.Base64.getUrlDecoder().decode(parts[1]);
            byte[] encrypted = java.util.Base64.getUrlDecoder().decode(parts[2]);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(credentialEncryptionKey, "AES"),
                    new GCMParameterSpec(128, iv));
            return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8).trim();
        } catch (Exception ex) { return null; }
    }

    private boolean storeCredential(String value) {
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, new javax.crypto.spec.SecretKeySpec(credentialEncryptionKey, "AES"),
                    new GCMParameterSpec(128, iv));
            String encoded = "v1:" + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(iv) + ":"
                    + java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(cipher.doFinal(value.getBytes(StandardCharsets.UTF_8)));
            Path temporary = credentialFile.resolveSibling(credentialFile.getFileName() + ".tmp");
            Files.writeString(temporary, encoded, StandardCharsets.UTF_8);
            restrictPermissions(temporary);
            Files.move(temporary, credentialFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            restrictPermissions(credentialFile);
            return true;
        } catch (Exception ex) {
            OZTools.logger().error("Failed to persist game connector credential: " + ex.getMessage());
            return false;
        }
    }

    private static byte[] encryptionKey(Path keyFile, Path credentialFile) {
        String configured = System.getenv("OZ_TOOLS_GAME_CONNECTOR_CREDENTIAL_KEY");
        if (configured != null) {
            if (configured.length() < 32) return null;
            try {
                return MessageDigest.getInstance("SHA-256").digest(configured.getBytes(StandardCharsets.UTF_8));
            } catch (Exception ex) {
                return null;
            }
        }
        try {
            if (Files.exists(keyFile)) {
                byte[] key = Base64.getUrlDecoder().decode(Files.readString(keyFile, StandardCharsets.UTF_8).trim());
                return key.length == 32 ? key : null;
            }
            if (Files.exists(credentialFile)) {
                OZTools.logger().warn("Existing game connector credential needs its previous encryption key; keep "
                        + "OZ_TOOLS_GAME_CONNECTOR_CREDENTIAL_KEY configured or reset the connector credential");
                return null;
            }
            byte[] key = new byte[32];
            new SecureRandom().nextBytes(key);
            Path temporary = keyFile.resolveSibling(keyFile.getFileName() + ".tmp");
            Files.writeString(temporary, Base64.getUrlEncoder().withoutPadding().encodeToString(key), StandardCharsets.UTF_8);
            restrictPermissions(temporary);
            Files.move(temporary, keyFile, StandardCopyOption.ATOMIC_MOVE);
            restrictPermissions(keyFile);
            OZTools.logger().info("Created private local connector key");
            return key;
        } catch (Exception ex) {
            return null;
        }
    }

    private static void restrictPermissions(Path file) {
        try {
            Files.setPosixFilePermissions(file, EnumSet.of(
                    PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE));
        } catch (UnsupportedOperationException ignored) {
            // Windows does not implement POSIX file permissions.
        } catch (Exception ignored) {
            // The game process owner still controls the private plugin directory.
        }
    }
}
