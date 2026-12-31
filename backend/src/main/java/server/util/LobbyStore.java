package server.util;

import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Persists, loads, and deletes serialized {@link Lobby} instances keyed by
 * 4-character lobby code.
 *
 * <p>When {@code FIRESTORE_PROJECT_ID} is configured, uses Firestore REST API v1
 * against the named Firestore Enterprise database ({@code FIRESTORE_DATABASE_ID},
 * default {@code "dictador-secreto-db"}) authenticated via the Cloud Run / GCE
 * metadata server using Java 17's built-in {@link HttpClient}.
 *
 * <p>When {@code FIRESTORE_PROJECT_ID} is empty (local development or unit tests),
 * gracefully falls back to local JSON files (or no-op if disabled) without throwing.
 */
public class LobbyStore {

    private static final Logger logger = LoggerFactory.getLogger(LobbyStore.class);

    public static final String ENV_FIRESTORE_PROJECT_ID = "FIRESTORE_PROJECT_ID";
    public static final String ENV_FIRESTORE_DATABASE_ID = "FIRESTORE_DATABASE_ID";
    public static final String ENV_LOBBY_STORE_DIR = "LOBBY_STORE_DIR";
    public static final String DEFAULT_DATABASE_ID = "dictador-secreto-db";

    private static final String METADATA_TOKEN_URL =
            "http://metadata.google.internal/computeMetadata/v1/instance/service-accounts/default/token";
    private static final String FIRESTORE_BASE_URL = "https://firestore.googleapis.com/v1";
    private static final String COLLECTION_NAME = "lobbies";
    private static final Duration HTTP_TIMEOUT = Duration.ofSeconds(10);
    private static final long TOKEN_EXPIRY_MARGIN_MS = 120_000L;

    private final String projectId;
    private final String databaseId;
    private final Path localFallbackDir;
    private final HttpClient httpClient;
    private final ExecutorService executor;

    private final Object tokenLock = new Object();
    private String cachedAccessToken;
    private long tokenExpiresAtMs;

    /**
     * Builds a {@link LobbyStore} from environment variables.
     */
    public static LobbyStore fromEnv() {
        String projectId = trimOrEmpty(System.getenv(ENV_FIRESTORE_PROJECT_ID));
        String databaseId = trimOrEmpty(System.getenv(ENV_FIRESTORE_DATABASE_ID));
        if (databaseId.isEmpty()) {
            databaseId = DEFAULT_DATABASE_ID;
        }

        Path fallbackDir = null;
        if (projectId.isEmpty()) {
            String dirEnv = trimOrEmpty(System.getenv(ENV_LOBBY_STORE_DIR));
            if (!"none".equalsIgnoreCase(dirEnv)) {
                fallbackDir = dirEnv.isEmpty()
                        ? Path.of(System.getProperty("java.io.tmpdir"), "dictador-secreto-lobbies")
                        : Path.of(dirEnv);
            }
        }
        return new LobbyStore(projectId, databaseId, fallbackDir);
    }

    /**
     * Creates a {@link LobbyStore} with explicit configuration (useful for tests).
     *
     * @param projectId        GCP project ID; empty/null enables local fallback mode.
     * @param databaseId       Firestore database ID (defaults to {@code dictador-secreto-db}).
     * @param localFallbackDir Local directory for fallback persistence when Firestore is disabled,
     *                         or {@code null} for no-op mode.
     */
    public LobbyStore(String projectId, String databaseId, Path localFallbackDir) {
        this.projectId = trimOrEmpty(projectId);
        String db = trimOrEmpty(databaseId);
        this.databaseId = db.isEmpty() ? DEFAULT_DATABASE_ID : db;
        this.localFallbackDir = localFallbackDir;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "lobby-store-writer");
            t.setDaemon(true);
            return t;
        });

        if (isFirestoreEnabled()) {
            logger.info("LobbyStore initialized with Firestore project='{}', database='{}'.",
                    this.projectId, this.databaseId);
        } else if (this.localFallbackDir != null) {
            try {
                Files.createDirectories(this.localFallbackDir);
                logger.info("LobbyStore initialized in local file fallback mode at '{}'.",
                        this.localFallbackDir);
            } catch (Exception e) {
                logger.warn("Could not create local LobbyStore directory '{}': {}",
                        this.localFallbackDir, e.getMessage());
            }
        } else {
            logger.info("LobbyStore initialized in no-op mode.");
        }
    }

    public boolean isFirestoreEnabled() {
        return !projectId.isEmpty();
    }

    /**
     * Serializes a {@link Lobby} using Java serialization + GZIP + Base64.
     */
    public static String serializeLobby(Lobby lobby) throws IOException {
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(baos);
             ObjectOutputStream oos = new ObjectOutputStream(gzip)) {
            oos.writeObject(lobby);
            oos.flush();
        }
        return Base64.getEncoder().encodeToString(baos.toByteArray());
    }

    /**
     * Deserializes a {@link Lobby} from a Base64-encoded GZIP stream.
     */
    public static Lobby deserializeLobby(String base64Payload) throws IOException, ClassNotFoundException {
        byte[] compressed = Base64.getDecoder().decode(base64Payload);
        try (ByteArrayInputStream bais = new ByteArrayInputStream(compressed);
             GZIPInputStream gzip = new GZIPInputStream(bais);
             ObjectInputStream ois = new ObjectInputStream(gzip)) {
            Object obj = ois.readObject();
            if (!(obj instanceof Lobby)) {
                throw new IOException("Deserialized object is not a Lobby.");
            }
            return (Lobby) obj;
        }
    }

    /**
     * Snapshots the lobby synchronously (thread-safe under {@code synchronized (lobby)})
     * and persists it asynchronously on the background single-thread executor.
     */
    public void saveAsync(String code, Lobby lobby) {
        if (code == null || code.isBlank() || lobby == null) {
            return;
        }
        final String payload;
        final long expiresAt;
        final long updatedAt = System.currentTimeMillis();
        synchronized (lobby) {
            if (lobby.hasTimedOut()) {
                return;
            }
            expiresAt = lobby.getTimeout();
            try {
                payload = serializeLobby(lobby);
            } catch (Exception e) {
                logger.warn("Failed to serialize lobby '{}' for async save: {}", code, e.getMessage());
                return;
            }
        }
        if (executor.isShutdown()) {
            saveSerialized(code, payload, expiresAt, updatedAt);
            return;
        }
        executor.submit(() -> saveSerialized(code, payload, expiresAt, updatedAt));
    }

    /**
     * Snapshots and persists a single lobby synchronously.
     */
    public void saveSync(String code, Lobby lobby) {
        if (code == null || code.isBlank() || lobby == null) {
            return;
        }
        final String payload;
        final long expiresAt;
        final long updatedAt = System.currentTimeMillis();
        synchronized (lobby) {
            if (lobby.hasTimedOut()) {
                return;
            }
            expiresAt = lobby.getTimeout();
            try {
                payload = serializeLobby(lobby);
            } catch (Exception e) {
                logger.warn("Failed to serialize lobby '{}' for sync save: {}", code, e.getMessage());
                return;
            }
        }
        saveSerialized(code, payload, expiresAt, updatedAt);
    }

    /**
     * Synchronously saves all unexpired lobbies in the provided map (for JVM shutdown hook).
     */
    public void saveAllSync(Map<String, Lobby> lobbies) {
        if (lobbies == null || lobbies.isEmpty()) {
            return;
        }
        for (Map.Entry<String, Lobby> entry : lobbies.entrySet()) {
            Lobby lobby = entry.getValue();
            if (lobby != null && !lobby.hasTimedOut()) {
                saveSync(entry.getKey(), lobby);
            }
        }
    }

    /**
     * Loads a single unexpired {@link Lobby} by code, or {@code null} if missing/expired/unreadable.
     */
    public Lobby load(String code) {
        if (code == null || code.isBlank()) {
            return null;
        }
        String normalized = code.trim().toUpperCase();
        if (isFirestoreEnabled()) {
            return loadFromFirestore(normalized);
        }
        return loadFromLocalFile(normalized);
    }

    /**
     * Loads all unexpired lobbies from the backing store (intended for startup).
     */
    public Map<String, Lobby> loadAll() {
        if (isFirestoreEnabled()) {
            return loadAllFromFirestore();
        }
        return loadAllFromLocalFiles();
    }

    /**
     * Deletes a lobby asynchronously (e.g. when expired).
     */
    public void deleteAsync(String code) {
        if (code == null || code.isBlank()) {
            return;
        }
        String normalized = code.trim().toUpperCase();
        if (executor.isShutdown()) {
            deleteSync(normalized);
            return;
        }
        executor.submit(() -> deleteSync(normalized));
    }

    /**
     * Deletes a lobby synchronously.
     */
    public void deleteSync(String code) {
        if (code == null || code.isBlank()) {
            return;
        }
        String normalized = code.trim().toUpperCase();
        if (isFirestoreEnabled()) {
            deleteFromFirestore(normalized);
        } else {
            deleteFromLocalFile(normalized);
        }
    }

    /**
     * Gracefully drains pending async writes on shutdown.
     */
    public void shutdown() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(5, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            executor.shutdownNow();
        }
    }

    // ==================== Internal Dispatch ====================

    private void saveSerialized(String code, String payload, long expiresAt, long updatedAt) {
        String normalized = code.trim().toUpperCase();
        if (isFirestoreEnabled()) {
            saveToFirestore(normalized, payload, expiresAt, updatedAt);
        } else {
            saveToLocalFile(normalized, payload, expiresAt, updatedAt);
        }
    }

    // ==================== Firestore REST API v1 ====================

    private String getAccessToken(boolean forceRefresh) {
        synchronized (tokenLock) {
            long now = System.currentTimeMillis();
            if (!forceRefresh && cachedAccessToken != null && now < tokenExpiresAtMs) {
                return cachedAccessToken;
            }
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create(METADATA_TOKEN_URL))
                        .timeout(Duration.ofSeconds(5))
                        .header("Metadata-Flavor", "Google")
                        .GET()
                        .build();
                HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() != 200) {
                    logger.warn("Metadata server returned HTTP {} when requesting access token.", resp.statusCode());
                    return null;
                }
                JSONObject json = new JSONObject(resp.body());
                String token = json.optString("access_token", "");
                long expiresInSec = json.optLong("expires_in", 300L);
                if (token.isEmpty()) {
                    logger.warn("Metadata server response did not contain access_token.");
                    return null;
                }
                cachedAccessToken = token;
                long ttlMs = Math.max(30_000L, expiresInSec * 1000L - TOKEN_EXPIRY_MARGIN_MS);
                tokenExpiresAtMs = now + ttlMs;
                return cachedAccessToken;
            } catch (Exception e) {
                logger.warn("Unable to fetch Cloud Run metadata access token: {}", e.getMessage());
                return null;
            }
        }
    }

    private String buildDocumentUrl(String code) {
        return FIRESTORE_BASE_URL
                + "/projects/" + urlEncode(projectId)
                + "/databases/" + urlEncode(databaseId)
                + "/documents/" + COLLECTION_NAME + "/" + urlEncode(code);
    }

    private String buildCollectionUrl(String pageToken) {
        String base = FIRESTORE_BASE_URL
                + "/projects/" + urlEncode(projectId)
                + "/databases/" + urlEncode(databaseId)
                + "/documents/" + COLLECTION_NAME + "?pageSize=200";
        if (pageToken != null && !pageToken.isEmpty()) {
            base += "&pageToken=" + urlEncode(pageToken);
        }
        return base;
    }

    private HttpResponse<String> sendAuthorizedRequest(
            String url, String method, String jsonBody) throws IOException, InterruptedException {
        String token = getAccessToken(false);
        if (token == null) {
            return null;
        }
        HttpResponse<String> resp = executeFirestoreHttp(url, method, jsonBody, token);
        if (resp != null && resp.statusCode() == 401) {
            token = getAccessToken(true);
            if (token != null) {
                resp = executeFirestoreHttp(url, method, jsonBody, token);
            }
        }
        return resp;
    }

    private HttpResponse<String> executeFirestoreHttp(
            String url, String method, String jsonBody, String token) throws IOException, InterruptedException {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(HTTP_TIMEOUT)
                .header("Authorization", "Bearer " + token);
        if (jsonBody != null) {
            builder.header("Content-Type", "application/json; charset=utf-8");
            builder.method(method, HttpRequest.BodyPublishers.ofString(jsonBody, StandardCharsets.UTF_8));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void saveToFirestore(String code, String payload, long expiresAt, long updatedAt) {
        try {
            JSONObject fields = new JSONObject();
            fields.put("payload", new JSONObject().put("stringValue", payload));
            fields.put("expiresAt", new JSONObject().put("integerValue", String.valueOf(expiresAt)));
            fields.put("updatedAt", new JSONObject().put("integerValue", String.valueOf(updatedAt)));

            JSONObject doc = new JSONObject();
            doc.put("fields", fields);

            HttpResponse<String> resp = sendAuthorizedRequest(buildDocumentUrl(code), "PATCH", doc.toString());
            if (resp == null) {
                return;
            }
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                logger.warn("Firestore PATCH for lobby '{}' failed with HTTP {}: {}",
                        code, resp.statusCode(), truncate(resp.body(), 240));
            }
        } catch (Exception e) {
            logger.warn("Failed saving lobby '{}' to Firestore: {}", code, e.getMessage());
        }
    }

    private Lobby loadFromFirestore(String code) {
        try {
            HttpResponse<String> resp = sendAuthorizedRequest(buildDocumentUrl(code), "GET", null);
            if (resp == null) {
                return null;
            }
            if (resp.statusCode() == 404) {
                return null;
            }
            if (resp.statusCode() != 200) {
                logger.warn("Firestore GET for lobby '{}' failed with HTTP {}: {}",
                        code, resp.statusCode(), truncate(resp.body(), 240));
                return null;
            }
            JSONObject doc = new JSONObject(resp.body());
            return parseFirestoreDocument(code, doc);
        } catch (Exception e) {
            logger.warn("Failed loading lobby '{}' from Firestore: {}", code, e.getMessage());
            return null;
        }
    }

    private Map<String, Lobby> loadAllFromFirestore() {
        Map<String, Lobby> result = new HashMap<>();
        try {
            String pageToken = null;
            int maxPages = 10;
            for (int page = 0; page < maxPages; page++) {
                HttpResponse<String> resp = sendAuthorizedRequest(buildCollectionUrl(pageToken), "GET", null);
                if (resp == null) {
                    break;
                }
                if (resp.statusCode() == 404) {
                    break;
                }
                if (resp.statusCode() != 200) {
                    logger.warn("Firestore LIST lobbies failed with HTTP {}: {}",
                            resp.statusCode(), truncate(resp.body(), 240));
                    break;
                }
                JSONObject body = new JSONObject(resp.body());
                JSONArray documents = body.optJSONArray("documents");
                if (documents != null) {
                    for (int i = 0; i < documents.length(); i++) {
                        JSONObject doc = documents.optJSONObject(i);
                        if (doc == null) {
                            continue;
                        }
                        String name = doc.optString("name", "");
                        int slashIdx = name.lastIndexOf('/');
                        if (slashIdx < 0 || slashIdx == name.length() - 1) {
                            continue;
                        }
                        String code = name.substring(slashIdx + 1).trim().toUpperCase();
                        Lobby lobby = parseFirestoreDocument(code, doc);
                        if (lobby != null) {
                            result.put(code, lobby);
                        }
                    }
                }
                pageToken = body.optString("nextPageToken", "");
                if (pageToken.isEmpty()) {
                    break;
                }
            }
        } catch (Exception e) {
            logger.warn("Failed listing lobbies from Firestore: {}", e.getMessage());
        }
        return result;
    }

    private Lobby parseFirestoreDocument(String code, JSONObject doc) {
        JSONObject fields = doc.optJSONObject("fields");
        if (fields == null) {
            return null;
        }
        long expiresAt = parseFirestoreInteger(fields.optJSONObject("expiresAt"));
        long now = System.currentTimeMillis();
        if (expiresAt <= now) {
            deleteAsync(code);
            return null;
        }
        JSONObject payloadField = fields.optJSONObject("payload");
        String payload = payloadField != null ? payloadField.optString("stringValue", "") : "";
        if (payload.isEmpty()) {
            return null;
        }
        try {
            Lobby lobby = deserializeLobby(payload);
            if (lobby.hasTimedOut()) {
                deleteAsync(code);
                return null;
            }
            return lobby;
        } catch (Exception e) {
            logger.warn("Corrupt or incompatible serialized lobby '{}' in Firestore; ignoring: {}",
                    code, e.getMessage());
            return null;
        }
    }

    private long parseFirestoreInteger(JSONObject field) {
        if (field == null) {
            return 0L;
        }
        Object raw = field.opt("integerValue");
        if (raw == null) {
            return 0L;
        }
        try {
            return Long.parseLong(raw.toString());
        } catch (NumberFormatException e) {
            return 0L;
        }
    }

    private void deleteFromFirestore(String code) {
        try {
            HttpResponse<String> resp = sendAuthorizedRequest(buildDocumentUrl(code), "DELETE", null);
            if (resp != null && resp.statusCode() != 200 && resp.statusCode() != 204 && resp.statusCode() != 404) {
                logger.warn("Firestore DELETE for lobby '{}' returned HTTP {}.", code, resp.statusCode());
            }
        } catch (Exception e) {
            logger.warn("Failed deleting lobby '{}' from Firestore: {}", code, e.getMessage());
        }
    }

    // ==================== Local File Fallback ====================

    private Path localFileFor(String code) {
        String safeCode = code.replaceAll("[^A-Z0-9_-]", "");
        return localFallbackDir.resolve(safeCode + ".json");
    }

    private void saveToLocalFile(String code, String payload, long expiresAt, long updatedAt) {
        if (localFallbackDir == null) {
            return;
        }
        try {
            Files.createDirectories(localFallbackDir);
            JSONObject obj = new JSONObject();
            obj.put("payload", payload);
            obj.put("expiresAt", expiresAt);
            obj.put("updatedAt", updatedAt);
            Path target = localFileFor(code);
            Path tmp = localFallbackDir.resolve(code + ".tmp." + Thread.currentThread().getId());
            Files.writeString(tmp, obj.toString(), StandardCharsets.UTF_8);
            Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            // Fall back to non-atomic move if filesystem does not support ATOMIC_MOVE
            try {
                Path target = localFileFor(code);
                JSONObject obj = new JSONObject();
                obj.put("payload", payload);
                obj.put("expiresAt", expiresAt);
                obj.put("updatedAt", updatedAt);
                Files.writeString(target, obj.toString(), StandardCharsets.UTF_8);
            } catch (Exception ex) {
                logger.warn("Failed writing local fallback file for lobby '{}': {}", code, ex.getMessage());
            }
        } catch (Exception e) {
            logger.warn("Failed writing local fallback file for lobby '{}': {}", code, e.getMessage());
        }
    }

    private Lobby loadFromLocalFile(String code) {
        if (localFallbackDir == null) {
            return null;
        }
        Path file = localFileFor(code);
        if (!Files.exists(file)) {
            return null;
        }
        try {
            String content = Files.readString(file, StandardCharsets.UTF_8);
            JSONObject obj = new JSONObject(content);
            long expiresAt = obj.optLong("expiresAt", 0L);
            if (expiresAt <= System.currentTimeMillis()) {
                deleteFromLocalFile(code);
                return null;
            }
            String payload = obj.optString("payload", "");
            if (payload.isEmpty()) {
                return null;
            }
            Lobby lobby = deserializeLobby(payload);
            if (lobby.hasTimedOut()) {
                deleteFromLocalFile(code);
                return null;
            }
            return lobby;
        } catch (Exception e) {
            logger.warn("Failed loading local fallback lobby '{}': {}", code, e.getMessage());
            return null;
        }
    }

    private Map<String, Lobby> loadAllFromLocalFiles() {
        Map<String, Lobby> result = new HashMap<>();
        if (localFallbackDir == null || !Files.exists(localFallbackDir)) {
            return result;
        }
        try (Stream<Path> files = Files.list(localFallbackDir)) {
            files.filter(p -> p.getFileName().toString().endsWith(".json")).forEach(p -> {
                String filename = p.getFileName().toString();
                String code = filename.substring(0, filename.length() - 5).toUpperCase();
                Lobby lobby = loadFromLocalFile(code);
                if (lobby != null) {
                    result.put(code, lobby);
                }
            });
        } catch (Exception e) {
            logger.warn("Failed scanning local fallback directory '{}': {}", localFallbackDir, e.getMessage());
        }
        return result;
    }

    private void deleteFromLocalFile(String code) {
        if (localFallbackDir == null) {
            return;
        }
        try {
            Files.deleteIfExists(localFileFor(code));
        } catch (Exception e) {
            logger.warn("Failed deleting local fallback file for lobby '{}': {}", code, e.getMessage());
        }
    }

    // ==================== Utilities ====================

    private static String trimOrEmpty(String s) {
        return s == null ? "" : s.trim();
    }

    private static String urlEncode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private static String truncate(String s, int maxLen) {
        if (s == null) {
            return "";
        }
        return s.length() <= maxLen ? s : s.substring(0, maxLen) + "...";
    }
}
