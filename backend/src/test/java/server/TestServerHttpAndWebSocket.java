package server;

import io.javalin.Javalin;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import server.util.LobbyStore;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Comparator;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.Assert.*;

/**
 * End-to-end HTTP + WebSocket integration tests for Center-of-Table mode,
 * mixed mode (local + remote players), PIN privacy, 15-min reconnect grace period,
 * and Cloud Run cold-start restoration via LobbyStore.
 */
public class TestServerHttpAndWebSocket {

    private Path tempDir;
    private LobbyStore store;
    private Javalin app;
    private int port;
    private HttpClient httpClient;

    @Before
    public void setUp() throws Exception {
        tempDir = Files.createTempDirectory("sh-server-int-");
        store = new LobbyStore("", "dictador-secreto-db", tempDir);
        app = SecretHitlerServer.startServer(0, store, false);
        port = app.port();
        httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @After
    public void tearDown() throws Exception {
        if (app != null) {
            app.stop();
        }
        if (store != null) {
            store.shutdown();
        }
        if (tempDir != null && Files.exists(tempDir)) {
            Files.walk(tempDir)
                    .sorted(Comparator.reverseOrder())
                    .forEach(p -> {
                        try {
                            Files.deleteIfExists(p);
                        } catch (Exception ignored) {
                        }
                    });
        }
    }

    private static class TestWsClient {
        final BlockingQueue<JSONObject> messages = new LinkedBlockingQueue<>();
        final StringBuilder partial = new StringBuilder();
        volatile boolean closed = false;
        WebSocket ws;

        void connect(HttpClient client, String url) throws Exception {
            CompletableFuture<WebSocket> future = client.newWebSocketBuilder()
                    .buildAsync(URI.create(url), new WebSocket.Listener() {
                        @Override
                        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                            partial.append(data);
                            if (last) {
                                String full = partial.toString();
                                partial.setLength(0);
                                messages.offer(new JSONObject(full));
                            }
                            webSocket.request(1);
                            return null;
                        }

                        @Override
                        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
                            closed = true;
                            return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
                        }
                    });
            this.ws = future.get(5, TimeUnit.SECONDS);
        }

        void send(JSONObject payload) throws Exception {
            ws.sendText(payload.toString(), true).get(5, TimeUnit.SECONDS);
        }

        JSONObject awaitType(String expectedType, long timeoutSec) throws Exception {
            long deadline = System.currentTimeMillis() + timeoutSec * 1000L;
            while (System.currentTimeMillis() < deadline) {
                long remain = Math.max(10L, deadline - System.currentTimeMillis());
                JSONObject msg = messages.poll(remain, TimeUnit.MILLISECONDS);
                if (msg != null && expectedType.equals(msg.optString("type"))) {
                    return msg;
                }
            }
            fail("Timed out waiting for WS packet type '" + expectedType + "'");
            return null;
        }

        void close() {
            if (ws != null && !closed) {
                try {
                    ws.sendClose(WebSocket.NORMAL_CLOSURE, "test done").get(2, TimeUnit.SECONDS);
                } catch (Exception ignored) {
                }
            }
        }
    }

    private HttpResponse<String> get(String path) throws Exception {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + path))
                .GET()
                .build();
        return httpClient.send(req, HttpResponse.BodyHandlers.ofString());
    }

    @Test
    public void testTableModeMixedModeReconnectAndColdStartRestore() throws Exception {
        // 1. Plain /new-lobby backward compatibility
        HttpResponse<String> plainResp = get("/new-lobby");
        assertEquals(200, plainResp.statusCode());
        assertEquals(4, plainResp.body().trim().length());

        // 2. JSON /new-lobby?format=json
        HttpResponse<String> jsonResp = get("/new-lobby?format=json");
        assertEquals(200, jsonResp.statusCode());
        JSONObject created = new JSONObject(jsonResp.body());
        String code = created.getString("lobby");
        String tableToken = created.getString("tableToken");
        long expiresAt = created.getLong("expiresAt");
        assertEquals(4, code.length());
        assertTrue(tableToken.length() >= 16);
        assertTrue(expiresAt > System.currentTimeMillis());

        // 3. /lobby-status for table
        JSONObject status = new JSONObject(
                get("/lobby-status?lobby=" + code + "&tableToken=" + tableToken).body());
        assertTrue(status.getBoolean("exists"));
        assertFalse(status.getBoolean("inGame"));
        assertTrue(status.getBoolean("canResume"));
        assertEquals("table", status.getString("mode"));

        // 4. Connect Center-of-Table WebSocket
        TestWsClient tableWs = new TestWsClient();
        tableWs.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&mode=table&tableToken=" + tableToken);
        JSONObject initialLobby = tableWs.awaitType("lobby", 5);
        assertTrue(initialLobby.getBoolean("isTableView"));

        // 5. Add a local player via table mode
        tableWs.send(new JSONObject()
                .put("command", "add-local-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Ana")
                .put("pin", "2580")
                .put("icon", "p2"));
        JSONObject afterAdd = tableWs.awaitType("lobby", 5);
        assertEquals(1, afterAdd.getJSONArray("localPlayers").length());
        assertEquals("Ana", afterAdd.getJSONArray("localPlayers").getString(0));
        assertEquals("p2", afterAdd.getJSONObject("icon").getString("Ana"));

        // 6. Join a remote player (Mixed Mode!)
        HttpResponse<String> loginOk = get("/check-login?lobby=" + code + "&name=Carlos");
        assertEquals(200, loginOk.statusCode());

        TestWsClient remoteWs = new TestWsClient();
        remoteWs.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&name=Carlos");
        JSONObject remoteLobby = remoteWs.awaitType("lobby", 5);
        assertFalse(remoteLobby.getBoolean("isTableView"));
        String carlosToken = remoteLobby.getString("sessionToken");
        assertNotNull(carlosToken);
        assertFalse(carlosToken.isEmpty());

        // Drain table lobby update showing Carlos joined
        JSONObject tableWithCarlos = tableWs.awaitType("lobby", 5);
        assertEquals(2, tableWithCarlos.getJSONArray("usernames").length());

        // 7. Disconnect remote player Carlos -> verify NOT kicked (15-min grace!)
        remoteWs.close();
        JSONObject tableAfterDisconnect = tableWs.awaitType("lobby", 5);
        assertEquals(2, tableAfterDisconnect.getJSONArray("usernames").length());
        JSONArray disconnected = tableAfterDisconnect.getJSONArray("disconnectedPlayers");
        assertEquals(1, disconnected.length());
        assertEquals("Carlos", disconnected.getString(0));

        // Verify /lobby-status & /check-login allow Carlos to resume with token
        JSONObject remoteStatus = new JSONObject(get(
                "/lobby-status?lobby=" + code + "&name=Carlos&token=" + carlosToken).body());
        assertTrue(remoteStatus.getBoolean("canResume"));
        assertEquals("remote", remoteStatus.getString("mode"));
        assertEquals(200, get("/check-login?lobby=" + code + "&name=Carlos&token=" + carlosToken).statusCode());
        // Wrong token must be rejected
        assertEquals(403, get("/check-login?lobby=" + code + "&name=Carlos&token=badtoken").statusCode());

        // Reconnect Carlos with his sessionToken
        TestWsClient remoteWs2 = new TestWsClient();
        remoteWs2.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&name=Carlos&token=" + carlosToken);
        JSONObject reconnectedLobby = remoteWs2.awaitType("lobby", 5);
        assertEquals(0, reconnectedLobby.getJSONArray("disconnectedPlayers").length());
        tableWs.awaitType("lobby", 5);

        // 8. Start game from table
        tableWs.send(new JSONObject()
                .put("command", "start-game")
                .put("lobby", code)
                .put("tableToken", tableToken));
        JSONObject tableGame = tableWs.awaitType("game", 5);
        assertTrue(tableGame.getBoolean("isTableView"));
        assertNotNull(tableGame.getString("dictatorName"));
        assertEquals("ROLE_REVEAL", tableGame.getJSONObject("pendingLocalActions").getString("Ana"));
        // Verify zero roles leaked on public table
        JSONObject pubPlayers = tableGame.getJSONObject("players");
        for (String pName : pubPlayers.keySet()) {
            assertFalse(pubPlayers.getJSONObject(pName).has("id"));
        }

        // Verify remote player received exact same dictatorName
        JSONObject remoteGame = remoteWs2.awaitType("game", 5);
        assertEquals(tableGame.getString("dictatorName"), remoteGame.getString("dictatorName"));
        assertTrue(remoteGame.getJSONObject("players").getJSONObject("Carlos").has("id"));

        // 9. Wrong PIN must send pin-error WITHOUT closing WebSocket
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Ana")
                .put("pin", "0000"));
        JSONObject pinErr = tableWs.awaitType("pin-error", 5);
        assertEquals("Ana", pinErr.getString("target"));
        assertFalse(tableWs.closed);

        // 10. Right PIN sends private-view with unlockToken
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Ana")
                .put("pin", "2580"));
        JSONObject privView = tableWs.awaitType("private-view", 5);
        String unlockToken = privView.getString("unlockToken");
        assertEquals("Ana", privView.getString("target"));
        assertTrue(privView.getBoolean("needsRoleReveal"));
        assertEquals("ROLE_REVEAL", privView.getString("pendingAction"));
        assertEquals(tableGame.getString("dictatorName"), privView.getString("dictatorName"));

        // 11. Ack role reveal with unlockToken -> clears unseenRolePlayers & locks table
        tableWs.send(new JSONObject()
                .put("command", "ack-role-reveal")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", "Ana")
                .put("unlockToken", unlockToken));
        JSONObject afterAck = tableWs.awaitType("game", 5);
        assertEquals(0, afterAck.getJSONArray("unseenRolePlayers").length());

        // 12. Simulate Cloud Run cold start: flush to store, wipe in-memory cache, then call /lobby-status
        tableWs.close();
        remoteWs2.close();
        // Wait briefly for async save to finish writing file
        Thread.sleep(300);
        SecretHitlerServer.resetServerState(store);

        JSONObject restoredStatus = new JSONObject(
                get("/lobby-status?lobby=" + code + "&tableToken=" + tableToken).body());
        assertTrue("Lobby should survive cold start via LobbyStore", restoredStatus.getBoolean("exists"));
        assertTrue(restoredStatus.getBoolean("inGame"));
        assertTrue(restoredStatus.getBoolean("canResume"));

        // Remote player Carlos should ALSO be able to resume after cold start
        JSONObject restoredCarlos = new JSONObject(get(
                "/lobby-status?lobby=" + code + "&name="
                        + URLEncoder.encode("Carlos", StandardCharsets.UTF_8)
                        + "&token=" + carlosToken).body());
        assertTrue("Remote player must be resumable after cold start", restoredCarlos.getBoolean("canResume"));
    }

    @Test
    public void testFullDelegatedTableTurnAndAutoLock() throws Exception {
        JSONObject created = new JSONObject(get("/new-lobby?format=json").body());
        String code = created.getString("lobby");
        String tableToken = created.getString("tableToken");

        TestWsClient tableWs = new TestWsClient();
        tableWs.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&mode=table&tableToken=" + tableToken);
        tableWs.awaitType("lobby", 5);

        String[] names = {"Ana", "Luis", "Eva", "Carlos", "Sofía"};
        String[] pins = {"1111", "2222", "3333", "4444", "5555"};
        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "add-local-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i])
                    .put("icon", "p" + (i + 1)));
            tableWs.awaitType("lobby", 5);
        }

        // Test select-local-icon & remove-local-player + re-add
        tableWs.send(new JSONObject()
                .put("command", "select-local-icon")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Sofía")
                .put("icon", "p19"));
        JSONObject afterIcon = tableWs.awaitType("lobby", 5);
        assertEquals("p19", afterIcon.getJSONObject("icon").getString("Sofía"));

        tableWs.send(new JSONObject()
                .put("command", "remove-local-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Sofía"));
        JSONObject afterRemove = tableWs.awaitType("lobby", 5);
        assertEquals(4, afterRemove.getJSONArray("localPlayers").length());

        tableWs.send(new JSONObject()
                .put("command", "add-local-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", "Sofía")
                .put("pin", "5555")
                .put("icon", "p19"));
        tableWs.awaitType("lobby", 5);

        // Start game & ack role reveals for all 5
        tableWs.send(new JSONObject()
                .put("command", "start-game")
                .put("lobby", code)
                .put("tableToken", tableToken));
        JSONObject gameState = tableWs.awaitType("game", 5);

        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "unlock-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i]));
            JSONObject pv = tableWs.awaitType("private-view", 5);
            tableWs.send(new JSONObject()
                    .put("command", "ack-role-reveal")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("actor", names[i])
                    .put("unlockToken", pv.getString("unlockToken")));
            gameState = tableWs.awaitType("game", 5);
        }

        assertEquals("CHANCELLOR_NOMINATION", gameState.getString("state"));
        String president = gameState.getString("president");
        int presIdx = java.util.Arrays.asList(names).indexOf(president);
        String nominee = names[(presIdx + 1) % names.length];

        // President unlocks & nominates chancellor
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject presView = tableWs.awaitType("private-view", 5);
        String oldPresUnlockToken = presView.getString("unlockToken");
        assertEquals("NOMINATE", presView.getString("pendingAction"));

        tableWs.send(new JSONObject()
                .put("command", "nominate-chancellor")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", oldPresUnlockToken)
                .put("target", nominee));
        gameState = tableWs.awaitType("game", 5);
        assertEquals("CHANCELLOR_VOTING", gameState.getString("state"));

        // Verify table auto-locked immediately after nomination: reusing oldPresUnlockToken MUST return pin-error!
        tableWs.send(new JSONObject()
                .put("command", "register-vote")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", oldPresUnlockToken)
                .put("vote", true));
        JSONObject reuseErr = tableWs.awaitType("pin-error", 5);
        assertEquals(president, reuseErr.getString("target"));
        assertFalse(tableWs.closed);

        // All 5 players unlock & vote YES
        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "unlock-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i]));
            JSONObject pv = tableWs.awaitType("private-view", 5);
            assertEquals("VOTE", pv.getString("pendingAction"));
            tableWs.send(new JSONObject()
                    .put("command", "register-vote")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("actor", names[i])
                    .put("unlockToken", pv.getString("unlockToken"))
                    .put("vote", true));
            gameState = tableWs.awaitType("game", 5);
        }

        assertEquals("LEGISLATIVE_PRESIDENT", gameState.getString("state"));
        assertFalse(gameState.has("presidentChoices"));

        // President unlocks & discards card 0
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject presCardsView = tableWs.awaitType("private-view", 5);
        assertEquals("PRESIDENT_CARDS", presCardsView.getString("pendingAction"));
        assertEquals(3, presCardsView.getJSONObject("gameState").getJSONArray("presidentChoices").length());

        tableWs.send(new JSONObject()
                .put("command", "register-president-choice")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", presCardsView.getString("unlockToken"))
                .put("choice", 0));
        gameState = tableWs.awaitType("game", 5);
        assertEquals("LEGISLATIVE_CHANCELLOR", gameState.getString("state"));
        assertFalse(gameState.has("chancellorChoices"));

        // Chancellor unlocks & enacts card 0
        int chanIdx = java.util.Arrays.asList(names).indexOf(nominee);
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", nominee)
                .put("pin", pins[chanIdx]));
        JSONObject chanCardsView = tableWs.awaitType("private-view", 5);
        assertEquals("CHANCELLOR_CARDS", chanCardsView.getString("pendingAction"));
        assertEquals(2, chanCardsView.getJSONObject("gameState").getJSONArray("chancellorChoices").length());

        tableWs.send(new JSONObject()
                .put("command", "register-chancellor-choice")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", nominee)
                .put("unlockToken", chanCardsView.getString("unlockToken"))
                .put("choice", 0));
        gameState = tableWs.awaitType("game", 5);
        assertEquals("POST_LEGISLATIVE", gameState.getString("state"));
        assertEquals(1, gameState.getInt("liberalPolicies") + gameState.getInt("fascistPolicies"));

        // President unlocks & ends term
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject endView = tableWs.awaitType("private-view", 5);
        assertEquals("END_TERM", endView.getString("pendingAction"));

        tableWs.send(new JSONObject()
                .put("command", "end-term")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", endView.getString("unlockToken")));
        gameState = tableWs.awaitType("game", 5);
        assertEquals("CHANCELLOR_NOMINATION", gameState.getString("state"));
        assertNotEquals(president, gameState.getString("president"));

        tableWs.close();
    }

    @Test
    public void testEpicModeHttpWebSocketDeclarationsAndCardObjects() throws Exception {
        // 1. Create EPIC lobby via HTTP query param
        HttpResponse<String> createdResp = get("/new-lobby?format=json&mode=EPIC");
        assertEquals(200, createdResp.statusCode());
        JSONObject created = new JSONObject(createdResp.body());
        String code = created.getString("lobby");
        String tableToken = created.getString("tableToken");
        assertEquals("EPIC", created.getString("gameMode"));

        JSONObject status = new JSONObject(
                get("/lobby-status?lobby=" + code + "&tableToken=" + tableToken).body());
        assertEquals("EPIC", status.getString("gameMode"));

        // 2. Connect table WS & test set-game-mode toggle CLASSIC -> EPIC
        TestWsClient tableWs = new TestWsClient();
        tableWs.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&mode=table&tableToken=" + tableToken);
        JSONObject lobbyMsg = tableWs.awaitType("lobby", 5);
        assertEquals("EPIC", lobbyMsg.getString("gameMode"));
        assertEquals("Hitler", lobbyMsg.getString("dictatorName"));

        tableWs.send(new JSONObject()
                .put("command", "set-game-mode")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("mode", "CLASSIC"));
        JSONObject afterClassic = tableWs.awaitType("lobby", 5);
        assertEquals("CLASSIC", afterClassic.getString("gameMode"));

        tableWs.send(new JSONObject()
                .put("command", "set-game-mode")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("mode", "EPIC"));
        JSONObject afterEpic = tableWs.awaitType("lobby", 5);
        assertEquals("EPIC", afterEpic.getString("gameMode"));

        // 3. Add 5 local players and start EPIC match
        String[] names = {"Ana", "Luis", "Eva", "Carlos", "Sofía"};
        String[] pins = {"1111", "2222", "3333", "4444", "5555"};
        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "add-local-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i])
                    .put("icon", "p" + (i + 1)));
            tableWs.awaitType("lobby", 5);
        }

        tableWs.send(new JSONObject()
                .put("command", "start-game")
                .put("lobby", code)
                .put("tableToken", tableToken));
        JSONObject gameState = tableWs.awaitType("game", 5);
        assertEquals("EPIC", gameState.getString("gameMode"));
        assertEquals("Hitler", gameState.getString("dictatorName"));
        assertEquals(7, gameState.getInt("liberalPoliciesToWin"));
        assertEquals(8, gameState.getInt("fascistPoliciesToWin"));
        assertEquals(5, gameState.getInt("minPoliciesForHitlerWin"));
        assertEquals(6, gameState.getInt("vetoUnlockThreshold"));
        assertFalse(gameState.getBoolean("hitlerKnowsFascists"));
        assertEquals(24, gameState.getInt("drawSize"));
        assertEquals("NONE", gameState.getString("activeCrisis"));
        assertTrue(gameState.isNull("lastPolicyCard"));
        assertTrue(gameState.isNull("leakedTopPolicy"));

        // Ack all role reveals & verify Hitler sees ONLY self in private view
        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "unlock-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i]));
            JSONObject pv = tableWs.awaitType("private-view", 5);
            assertEquals("Hitler", pv.getString("dictatorName"));
            if ("HITLER".equals(pv.getString("role"))) {
                JSONObject playersObj = pv.getJSONObject("gameState").getJSONObject("players");
                int visibleRoles = 0;
                for (String pName : names) {
                    if (playersObj.getJSONObject(pName).has("id")) {
                        visibleRoles++;
                    }
                }
                assertEquals("Hitler must NOT see fascists in 5p EPIC mode", 1, visibleRoles);
            }
            tableWs.send(new JSONObject()
                    .put("command", "ack-role-reveal")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("actor", names[i])
                    .put("unlockToken", pv.getString("unlockToken")));
            gameState = tableWs.awaitType("game", 5);
        }

        // Complete 1 round through nomination -> voting -> president cards -> chancellor cards
        String president = gameState.getString("president");
        int presIdx = java.util.Arrays.asList(names).indexOf(president);
        String nominee = names[(presIdx + 1) % names.length];
        int chanIdx = java.util.Arrays.asList(names).indexOf(nominee);

        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject nomPv = tableWs.awaitType("private-view", 5);
        tableWs.send(new JSONObject()
                .put("command", "nominate-chancellor")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", nomPv.getString("unlockToken"))
                .put("target", nominee));
        gameState = tableWs.awaitType("game", 5);

        for (int i = 0; i < names.length; i++) {
            tableWs.send(new JSONObject()
                    .put("command", "unlock-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i]));
            JSONObject pv = tableWs.awaitType("private-view", 5);
            tableWs.send(new JSONObject()
                    .put("command", "register-vote")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("actor", names[i])
                    .put("unlockToken", pv.getString("unlockToken"))
                    .put("vote", true));
            gameState = tableWs.awaitType("game", 5);
        }

        // President unlocks: verify readable presidentChoiceCards & presidentDiscardsRemaining
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject presPv = tableWs.awaitType("private-view", 5);
        JSONObject presGs = presPv.getJSONObject("gameState");
        assertEquals(3, presGs.getJSONArray("presidentChoiceCards").length());
        assertEquals(1, presGs.getInt("presidentDiscardsRemaining"));
        JSONObject firstCard = presGs.getJSONArray("presidentChoiceCards").getJSONObject(0);
        assertFalse(firstCard.getString("id").isBlank());
        assertFalse(firstCard.getString("title").isBlank());
        assertFalse(firstCard.getString("description").isBlank());

        tableWs.send(new JSONObject()
                .put("command", "register-president-choice")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", presPv.getString("unlockToken"))
                .put("choice", 0));
        gameState = tableWs.awaitType("game", 5);

        // Chancellor unlocks: verify chancellorChoiceCards and enact card 0
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", nominee)
                .put("pin", pins[chanIdx]));
        JSONObject chanPv = tableWs.awaitType("private-view", 5);
        assertEquals(2, chanPv.getJSONObject("gameState").getJSONArray("chancellorChoiceCards").length());

        tableWs.send(new JSONObject()
                .put("command", "register-chancellor-choice")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", nominee)
                .put("unlockToken", chanPv.getString("unlockToken"))
                .put("choice", 0));
        gameState = tableWs.awaitType("game", 5);
        assertEquals("POST_LEGISLATIVE", gameState.getString("state"));
        assertFalse(gameState.isNull("lastPolicyCard"));
        assertEquals(1, gameState.getJSONArray("roundHistory").length());

        // President unlocks in POST_LEGISLATIVE -> submits register-declaration -> STILL UNLOCKED for end-term!
        tableWs.send(new JSONObject()
                .put("command", "unlock-player")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("target", president)
                .put("pin", pins[presIdx]));
        JSONObject postPv = tableWs.awaitType("private-view", 5);
        String postUnlockToken = postPv.getString("unlockToken");
        assertTrue(postPv.getBoolean("canDeclare"));

        tableWs.send(new JSONObject()
                .put("command", "register-declaration")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", postUnlockToken)
                .put("claim", "2R1A"));
        JSONObject refreshedPostPv = tableWs.awaitType("private-view", 5);
        assertFalse(refreshedPostPv.getBoolean("canDeclare"));
        JSONObject afterDeclGame = tableWs.awaitType("game", 5);
        assertEquals("2R1A", afterDeclGame.getJSONArray("roundHistory").getJSONObject(0).getString("presidentClaim"));

        // Immediately send end-term with the SAME unlockToken (no re-unlock needed!)
        tableWs.send(new JSONObject()
                .put("command", "end-term")
                .put("lobby", code)
                .put("tableToken", tableToken)
                .put("actor", president)
                .put("unlockToken", postUnlockToken));
        JSONObject nextRoundGame = tableWs.awaitType("game", 5);
        assertEquals("CHANCELLOR_NOMINATION", nextRoundGame.getString("state"));
        assertEquals(2, nextRoundGame.getInt("round"));

        tableWs.close();
    }

    @Test
    public void testEpicPowerWebSocketCommandsEndToEnd() throws Exception {
        JSONObject created = new JSONObject(get("/new-lobby?format=json&mode=EPIC").body());
        String code = created.getString("lobby");
        String tableToken = created.getString("tableToken");

        TestWsClient tableWs = new TestWsClient();
        tableWs.connect(httpClient,
                "ws://127.0.0.1:" + port + "/game?lobby=" + code + "&mode=table&tableToken=" + tableToken);
        tableWs.awaitType("lobby", 5);

        String[] names = {"Ana", "Luis", "Eva", "Carlos", "Sofía"};
        String[] pins = {"1111", "2222", "3333", "4444", "5555"};
        java.util.Map<String, String> pinMap = new java.util.HashMap<>();
        for (int i = 0; i < names.length; i++) {
            pinMap.put(names[i], pins[i]);
            tableWs.send(new JSONObject()
                    .put("command", "add-local-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", names[i])
                    .put("pin", pins[i])
                    .put("icon", "p" + (i + 1)));
            tableWs.awaitType("lobby", 5);
        }

        tableWs.send(new JSONObject()
                .put("command", "start-game")
                .put("lobby", code)
                .put("tableToken", tableToken));
        JSONObject gameState = tableWs.awaitType("game", 5);

        String hitlerName = null;
        for (String name : names) {
            tableWs.send(new JSONObject()
                    .put("command", "unlock-player")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("target", name)
                    .put("pin", pinMap.get(name)));
            JSONObject pv = tableWs.awaitType("private-view", 5);
            if ("HITLER".equals(pv.getString("role"))) {
                hitlerName = name;
            }
            tableWs.send(new JSONObject()
                    .put("command", "ack-role-reveal")
                    .put("lobby", code)
                    .put("tableToken", tableToken)
                    .put("actor", name)
                    .put("unlockToken", pv.getString("unlockToken")));
            gameState = tableWs.awaitType("game", 5);
        }
        assertNotNull(hitlerName);

        boolean testedBlueAudit = false;
        boolean testedBlueImmunity = false;
        boolean testedBanChancellor = false;

        int safety = 120;
        while (!(testedBlueAudit && testedBlueImmunity && testedBanChancellor) && safety-- > 0) {
            String state = gameState.getString("state");
            if (state.contains("VICTORY")) {
                break;
            }
            String pres = gameState.optString("president", "");
            String chan = gameState.optString("chancellor", "");
            boolean wantBlue = !testedBlueImmunity;

            switch (state) {
                case "CHANCELLOR_NOMINATION": {
                    String lastChan = gameState.optString("lastChancellor", "");
                    String banned = gameState.optString("bannedChancellor", "");
                    String crisis = gameState.optString("activeCrisis", "NONE");
                    String pick = null;
                    for (String candidate : names) {
                        boolean alive = gameState.getJSONObject("players").getJSONObject(candidate).getBoolean("alive");
                        if (!alive || candidate.equals(pres) || candidate.equals(hitlerName)) {
                            continue;
                        }
                        if (!"TERM_AMNESTY".equals(crisis) && candidate.equals(lastChan)) {
                            continue;
                        }
                        if (candidate.equals(banned)) {
                            continue;
                        }
                        pick = candidate;
                        break;
                    }
                    if (pick == null) {
                        for (String candidate : names) {
                            boolean alive = gameState.getJSONObject("players").getJSONObject(candidate).getBoolean("alive");
                            if (alive && !candidate.equals(pres) && !candidate.equals(lastChan)) {
                                pick = candidate;
                                break;
                            }
                        }
                    }
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    tableWs.send(new JSONObject()
                            .put("command", "nominate-chancellor")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", pick));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "CHANCELLOR_VOTING": {
                    for (String voter : names) {
                        boolean alive = gameState.getJSONObject("players").getJSONObject(voter).getBoolean("alive");
                        if (!alive) {
                            continue;
                        }
                        tableWs.send(new JSONObject()
                                .put("command", "unlock-player")
                                .put("lobby", code)
                                .put("tableToken", tableToken)
                                .put("target", voter)
                                .put("pin", pinMap.get(voter)));
                        JSONObject pv = tableWs.awaitType("private-view", 5);
                        tableWs.send(new JSONObject()
                                .put("command", "register-vote")
                                .put("lobby", code)
                                .put("tableToken", tableToken)
                                .put("actor", voter)
                                .put("unlockToken", pv.getString("unlockToken"))
                                .put("vote", true));
                        gameState = tableWs.awaitType("game", 5);
                        if (!"CHANCELLOR_VOTING".equals(gameState.getString("state"))) {
                            break;
                        }
                    }
                    break;
                }
                case "LEGISLATIVE_PRESIDENT": {
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    String token = pv.getString("unlockToken");
                    while (true) {
                        JSONArray cards = pv.getJSONObject("gameState").getJSONArray("presidentChoiceCards");
                        int discardIdx = 0;
                        String unwanted = wantBlue ? "FASCIST" : "LIBERAL";
                        for (int i = 0; i < cards.length(); i++) {
                            if (unwanted.equals(cards.getJSONObject(i).getString("type"))) {
                                discardIdx = i;
                                break;
                            }
                        }
                        tableWs.send(new JSONObject()
                                .put("command", "register-president-choice")
                                .put("lobby", code)
                                .put("tableToken", tableToken)
                                .put("actor", pres)
                                .put("unlockToken", token)
                                .put("choice", discardIdx));
                        if (cards.length() > 3) {
                            // EMERGENCY_DRAW: stays unlocked and pushes refreshed private-view!
                            pv = tableWs.awaitType("private-view", 5);
                            assertEquals(3, pv.getJSONObject("gameState").getJSONArray("presidentChoiceCards").length());
                            assertEquals(1, pv.getJSONObject("gameState").getInt("presidentDiscardsRemaining"));
                            gameState = tableWs.awaitType("game", 5);
                        } else {
                            gameState = tableWs.awaitType("game", 5);
                            break;
                        }
                    }
                    break;
                }
                case "LEGISLATIVE_CHANCELLOR": {
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", chan)
                            .put("pin", pinMap.get(chan)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    JSONArray cards = pv.getJSONObject("gameState").getJSONArray("chancellorChoiceCards");
                    int enactIdx = 0;
                    String desired = wantBlue ? "LIBERAL" : "FASCIST";
                    for (int i = 0; i < cards.length(); i++) {
                        if (desired.equals(cards.getJSONObject(i).getString("type"))) {
                            enactIdx = i;
                            break;
                        }
                    }
                    tableWs.send(new JSONObject()
                            .put("command", "register-chancellor-choice")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", chan)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("choice", enactIdx));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "PRESIDENTIAL_POWER_BLUE_AUDIT": {
                    assertEquals("BLUE_AUDIT", gameState.getJSONObject("pendingLocalActions").getString(pres));
                    assertFalse("Public table must NEVER leak auditCards", gameState.has("auditCards"));
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    assertEquals("BLUE_AUDIT", pv.getString("pendingAction"));
                    assertEquals(2, pv.getJSONObject("gameState").getJSONArray("auditCards").length());
                    tableWs.send(new JSONObject()
                            .put("command", "register-blue-audit")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("choice", 0));
                    gameState = tableWs.awaitType("game", 5);
                    assertEquals("POST_LEGISLATIVE", gameState.getString("state"));
                    testedBlueAudit = true;
                    break;
                }
                case "PRESIDENTIAL_POWER_BLUE_IMMUNITY": {
                    assertEquals("BLUE_IMMUNITY", gameState.getJSONObject("pendingLocalActions").getString(pres));
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    assertEquals("BLUE_IMMUNITY", pv.getString("pendingAction"));
                    tableWs.send(new JSONObject()
                            .put("command", "register-blue-immunity")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", pres));
                    gameState = tableWs.awaitType("game", 5);
                    assertEquals("POST_LEGISLATIVE", gameState.getString("state"));
                    assertEquals(pres, gameState.getString("protectedPlayer"));
                    testedBlueImmunity = true;
                    break;
                }
                case "PRESIDENTIAL_POWER_BAN_CHANCELLOR": {
                    assertEquals("BAN_CHANCELLOR", gameState.getJSONObject("pendingLocalActions").getString(pres));
                    String banTarget = java.util.Arrays.stream(names)
                            .filter(n -> !n.equals(pres))
                            .findFirst().orElseThrow();
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    assertEquals("BAN_CHANCELLOR", pv.getString("pendingAction"));
                    tableWs.send(new JSONObject()
                            .put("command", "register-ban-chancellor")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", banTarget));
                    gameState = tableWs.awaitType("game", 5);
                    assertEquals("POST_LEGISLATIVE", gameState.getString("state"));
                    testedBanChancellor = true;
                    break;
                }
                case "PRESIDENTIAL_POWER_INVESTIGATE": {
                    String invTarget = java.util.Arrays.stream(names)
                            .filter(n -> !n.equals(pres))
                            .findFirst().orElseThrow();
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    tableWs.send(new JSONObject()
                            .put("command", "get-investigation")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", invTarget));
                    tableWs.awaitType("investigation", 5);
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "PRESIDENTIAL_POWER_PEEK": {
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    assertEquals(3, pv.getJSONObject("gameState").getJSONArray("peekCards").length());
                    tableWs.send(new JSONObject()
                            .put("command", "register-peek")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken")));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "PRESIDENTIAL_POWER_ELECTION": {
                    String elecTarget = java.util.Arrays.stream(names)
                            .filter(n -> !n.equals(pres))
                            .findFirst().orElseThrow();
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    tableWs.send(new JSONObject()
                            .put("command", "register-special-election")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", elecTarget));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "PRESIDENTIAL_POWER_EXECUTION": {
                    final String hitlerRef = hitlerName;
                    String execTarget = java.util.Arrays.stream(names)
                            .filter(n -> !n.equals(pres) && !n.equals(hitlerRef))
                            .findFirst().orElseThrow();
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    tableWs.send(new JSONObject()
                            .put("command", "register-execution")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken"))
                            .put("target", execTarget));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "POST_LEGISLATIVE": {
                    tableWs.send(new JSONObject()
                            .put("command", "unlock-player")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("target", pres)
                            .put("pin", pinMap.get(pres)));
                    JSONObject pv = tableWs.awaitType("private-view", 5);
                    tableWs.send(new JSONObject()
                            .put("command", "end-term")
                            .put("lobby", code)
                            .put("tableToken", tableToken)
                            .put("actor", pres)
                            .put("unlockToken", pv.getString("unlockToken")));
                    gameState = tableWs.awaitType("game", 5);
                    break;
                }
                case "INFILTRATOR_OATH": {
                    for (String candidate : pinMap.keySet()) {
                        tableWs.send(new JSONObject()
                                .put("command", "unlock-player")
                                .put("lobby", code)
                                .put("tableToken", tableToken)
                                .put("target", candidate)
                                .put("pin", pinMap.get(candidate)));
                        JSONObject pv = tableWs.awaitType("private-view", 5);
                        if ("INFILTRATOR_OATH".equals(pv.optString("pendingAction"))) {
                            tableWs.send(new JSONObject()
                                    .put("command", "swear-oath")
                                    .put("lobby", code)
                                    .put("tableToken", tableToken)
                                    .put("actor", candidate)
                                    .put("unlockToken", pv.getString("unlockToken"))
                                    .put("alliance", "LIBERAL"));
                            gameState = tableWs.awaitType("game", 5);
                            break;
                        } else {
                            tableWs.send(new JSONObject()
                                    .put("command", "lock-table")
                                    .put("lobby", code)
                                    .put("tableToken", tableToken));
                        }
                    }
                    break;
                }
                default:
                    fail("Unexpected state: " + state);
            }
        }

        assertTrue("Expected BLUE_AUDIT WS command to be exercised", testedBlueAudit);
        assertTrue("Expected BLUE_IMMUNITY WS command to be exercised", testedBlueImmunity);
        assertTrue("Expected BAN_CHANCELLOR WS command to be exercised", testedBanChancellor);

        tableWs.close();
    }
}
