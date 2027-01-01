package server;

import game.GameMode;
import game.GameState;
import game.datastructures.Identity;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.websocket.WsCloseContext;
import io.javalin.websocket.WsConnectContext;
import io.javalin.websocket.WsContext;
import io.javalin.websocket.WsMessageContext;

import org.eclipse.jetty.websocket.api.StatusCode;
import org.json.JSONException;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import server.util.GameToJSONConverter;
import server.util.Lobby;
import server.util.LobbyStore;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

public class SecretHitlerServer {

    ////// Static Fields
    // <editor-fold desc="Static Fields">
    public static final int DEFAULT_PORT_NUMBER = 4040;

    // Passed to server
    public static final String PARAM_LOBBY = "lobby";
    public static final String PARAM_NAME = "name";
    public static final String PARAM_COMMAND = "command";
    public static final String PARAM_TARGET = "target";
    public static final String PARAM_VOTE = "vote";
    public static final String PARAM_VETO = "veto";
    public static final String PARAM_CHOICE = "choice"; // the index of the chosen policy.
    public static final String PARAM_ICON = "icon";
    public static final String PARAM_MODE = "mode";
    public static final String PARAM_TABLE_TOKEN = "tableToken";
    public static final String PARAM_TOKEN = "token";
    public static final String PARAM_ACTOR = "actor";
    public static final String PARAM_UNLOCK_TOKEN = "unlockToken";
    public static final String PARAM_PIN = "pin";
    public static final String PARAM_FORMAT = "format";
    public static final String PARAM_CLAIM = "claim";
    public static final String PARAM_ALLIANCE = "alliance";

    public static final String MODE_TABLE = "table";

    // Passed to client
    public static final String PARAM_PACKET_TYPE = "type";
    public static final String PACKET_INVESTIGATION = "investigation";
    public static final String PACKET_GAME_STATE = "game";
    public static final String PACKET_LOBBY = "lobby";
    public static final String PACKET_OK = "ok";
    public static final String PACKET_PONG = "pong";
    public static final String PACKET_PRIVATE_VIEW = "private-view";
    public static final String PACKET_PIN_ERROR = "pin-error";
    public static final String PACKET_ERROR = "error";

    public static final String PARAM_INVESTIGATION = "investigation";
    public static final String FASCIST = "FASCIST";
    public static final String LIBERAL = "LIBERAL";

    // Websocket commands
    public static final String COMMAND_PING = "ping";
    public static final String COMMAND_START_GAME = "start-game";
    public static final String COMMAND_SET_GAME_MODE = "set-game-mode";
    public static final String COMMAND_GET_STATE = "get-state";
    public static final String COMMAND_SET_LOBBY_SIZE = "set-lobby-size";
    public static final String COMMAND_SELECT_ICON = "select-icon";
    public static final String COMMAND_NOMINATE_CHANCELLOR = "nominate-chancellor";
    public static final String COMMAND_REGISTER_VOTE = "register-vote";
    public static final String COMMAND_REGISTER_PRESIDENT_CHOICE = "register-president-choice";
    public static final String COMMAND_REGISTER_CHANCELLOR_CHOICE = "register-chancellor-choice";
    public static final String COMMAND_REGISTER_CHANCELLOR_VETO = "chancellor-veto";
    public static final String COMMAND_REGISTER_PRESIDENT_VETO = "president-veto";

    public static final String COMMAND_REGISTER_EXECUTION = "register-execution";
    public static final String COMMAND_REGISTER_SPECIAL_ELECTION = "register-special-election";
    public static final String COMMAND_GET_INVESTIGATION = "get-investigation";
    public static final String COMMAND_REGISTER_PEEK = "register-peek";
    public static final String COMMAND_REGISTER_BAN_CHANCELLOR = "register-ban-chancellor";
    public static final String COMMAND_REGISTER_BLUE_AUDIT = "register-blue-audit";
    public static final String COMMAND_REGISTER_BLUE_IMMUNITY = "register-blue-immunity";
    public static final String COMMAND_REGISTER_DECLARATION = "register-declaration";
    public static final String COMMAND_SWEAR_OATH = "swear-oath";
    public static final String COMMAND_END_TERM = "end-term";

    // Table-mode management commands
    public static final String COMMAND_ADD_LOCAL_PLAYER = "add-local-player";
    public static final String COMMAND_REMOVE_LOCAL_PLAYER = "remove-local-player";
    public static final String COMMAND_SELECT_LOCAL_ICON = "select-local-icon";
    public static final String COMMAND_KICK_PLAYER = "kick-player";
    public static final String COMMAND_UNLOCK_PLAYER = "unlock-player";
    public static final String COMMAND_ACK_ROLE_REVEAL = "ack-role-reveal";
    public static final String COMMAND_LOCK_TABLE = "lock-table";

    private static final String CODE_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTWXYZ"; // u,v characters can look ambiguous
    private static final int CODE_LENGTH = 4;

    private static final float UPDATE_FREQUENCY_SECONDS = 60;
    // </editor-fold>

    ///// Private Fields
    // <editor-fold desc="Private Fields">

    transient private static ConcurrentHashMap<WsContext, Lobby> userToLobby = new ConcurrentHashMap<>();
    transient private static ConcurrentHashMap<WsContext, Lobby> tableConnections = new ConcurrentHashMap<>();
    private static ConcurrentHashMap<String, Lobby> codeToLobby = new ConcurrentHashMap<>();
    private static LobbyStore lobbyStore = LobbyStore.fromEnv();
    private static Timer cleanupTimer;

    private static final Logger logger = LoggerFactory.getLogger(SecretHitlerServer.class);
    // </editor-fold>

    ////// Server Lifecycle

    private static void printLobbyStatus() {
        synchronized (codeToLobby) {
            logger.info("Lobbies (" + codeToLobby.mappingCount() + ") : " + codeToLobby.keySet());
            for (Map.Entry<String, Lobby> entry : codeToLobby.entrySet()) {
                logger.debug("Lobby " + entry.getKey() + ": " + entry.getValue().getUserNames());
            }
        }
    }

    private static int getAssignedPort() {
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            return Integer.parseInt(envPort.trim());
        }
        return DEFAULT_PORT_NUMBER;
    }

    public static void main(String[] args) {
        startServer(getAssignedPort(), LobbyStore.fromEnv(), true);
    }

    /**
     * Starts a configured Javalin server with the given port and {@link LobbyStore}.
     * Exposed as public for integration testing with ephemeral ports.
     */
    public static Javalin startServer(int port, LobbyStore store, boolean installShutdownHook) {
        resetServerState(store);
        loadPersistedLobbies();
        removeInactiveLobbies();

        Javalin serverApp = Javalin.create(config -> {
            config.plugins.enableCors(cors -> {
                cors.add(it -> {
                    it.anyHost();
                });
            });
        });

        serverApp.get("/check-login", SecretHitlerServer::checkLogin);
        serverApp.get("/new-lobby", SecretHitlerServer::createNewLobby);
        serverApp.get("/lobby-status", SecretHitlerServer::lobbyStatus);
        serverApp.get("/ping", SecretHitlerServer::ping);

        serverApp.ws("/game", wsHandler -> {
            wsHandler.onConnect(SecretHitlerServer::onWebsocketConnect);
            wsHandler.onMessage(SecretHitlerServer::onWebSocketMessage);
            wsHandler.onClose(SecretHitlerServer::onWebSocketClose);
        });

        if (installShutdownHook) {
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                logger.info("Saving active lobbies before shutdown.");
                if (lobbyStore != null) {
                    lobbyStore.saveAllSync(codeToLobby);
                    lobbyStore.shutdown();
                }
                printLobbyStatus();
            }, "lobby-shutdown-hook"));
        }

        if (cleanupTimer != null) {
            cleanupTimer.cancel();
        }
        int periodMs = (int) (UPDATE_FREQUENCY_SECONDS * 1000.0f);
        cleanupTimer = new Timer("lobby-cleanup-timer", true);
        cleanupTimer.schedule(new TimerTask() {
            @Override
            public void run() {
                removeInactiveLobbies();
                if (!codeToLobby.isEmpty()) {
                    printLobbyStatus();
                }
            }
        }, periodMs, periodMs);

        // Bind and accept traffic only after all HTTP & WebSocket routes are registered.
        serverApp.start(port);
        return serverApp;
    }

    /**
     * Resets in-memory state and switches the backing {@link LobbyStore} (primarily for tests).
     */
    public static void resetServerState(LobbyStore store) {
        userToLobby.clear();
        tableConnections.clear();
        codeToLobby.clear();
        lobbyStore = store != null ? store : LobbyStore.fromEnv();
    }

    private static void loadPersistedLobbies() {
        if (lobbyStore == null) {
            return;
        }
        try {
            Map<String, Lobby> loaded = lobbyStore.loadAll();
            for (Map.Entry<String, Lobby> entry : loaded.entrySet()) {
                String code = normalizeCode(entry.getKey());
                Lobby lobby = entry.getValue();
                if (lobby != null && !lobby.hasTimedOut()) {
                    attachPersistenceCallback(code, lobby);
                    codeToLobby.put(code, lobby);
                }
            }
            if (!loaded.isEmpty()) {
                logger.info("Restored {} active lobbies from LobbyStore.", codeToLobby.size());
            }
        } catch (Exception e) {
            logger.warn("Error loading persisted lobbies on startup: {}", e.getMessage());
        }
        printLobbyStatus();
    }

    private static void attachPersistenceCallback(String code, Lobby lobby) {
        lobby.setOnStateChangedCallback(() -> persistLobbyAsync(code, lobby));
    }

    private static void persistLobbyAsync(String code, Lobby lobby) {
        if (lobbyStore != null && code != null && lobby != null && !lobby.hasTimedOut()) {
            lobbyStore.saveAsync(code, lobby);
        }
    }

    private static String normalizeCode(String code) {
        return code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
    }

    /**
     * Looks up a lobby in memory, or lazily loads it from {@link LobbyStore} on cache miss
     * (supporting transparent Cloud Run cold-start recovery). Evicts expired lobbies.
     */
    static Lobby getOrLoadLobby(String rawCode) {
        String code = normalizeCode(rawCode);
        if (code.isEmpty()) {
            return null;
        }
        Lobby lobby = codeToLobby.get(code);
        if (lobby != null) {
            if (lobby.hasTimedOut()) {
                evictExpiredLobby(code, lobby);
                return null;
            }
            return lobby;
        }

        if (lobbyStore != null) {
            Lobby restored = lobbyStore.load(code);
            if (restored != null && !restored.hasTimedOut()) {
                attachPersistenceCallback(code, restored);
                Lobby existing = codeToLobby.putIfAbsent(code, restored);
                logger.info("Restored lobby '{}' on demand from LobbyStore.", code);
                return existing != null ? existing : restored;
            }
        }
        return null;
    }

    private static void evictExpiredLobby(String code, Lobby lobby) {
        codeToLobby.remove(code, lobby);
        synchronized (lobby) {
            for (WsContext ctx : lobby.getConnections()) {
                safeClose(ctx, StatusCode.NORMAL, "The lobby has timed out.");
                userToLobby.remove(ctx);
                tableConnections.remove(ctx);
            }
        }
        if (lobbyStore != null) {
            lobbyStore.deleteAsync(code);
        }
    }

    /**
     * Checks for and removes any lobbies that have timed out (15-min TTL).
     */
    private static void removeInactiveLobbies() {
        Set<String> removedLobbyCodes = new HashSet<>();
        Iterator<Map.Entry<String, Lobby>> itr = codeToLobby.entrySet().iterator();
        while (itr.hasNext()) {
            Map.Entry<String, Lobby> entry = itr.next();
            String code = entry.getKey();
            Lobby lobby = entry.getValue();
            if (lobby.hasTimedOut()) {
                synchronized (lobby) {
                    for (WsContext ctx : lobby.getConnections()) {
                        safeClose(ctx, StatusCode.NORMAL, "The lobby has timed out.");
                        userToLobby.remove(ctx);
                        tableConnections.remove(ctx);
                    }
                }
                removedLobbyCodes.add(code);
                itr.remove();
                if (lobbyStore != null) {
                    lobbyStore.deleteAsync(code);
                }
            }
        }
        if (!removedLobbyCodes.isEmpty()) {
            logger.info("Removed {} inactive lobbies: {}", removedLobbyCodes.size(), removedLobbyCodes);
            printLobbyStatus();
        }
    }

    /////// HTTP Endpoints
    // <editor-fold desc="Get Requests">

    public static void ping(Context ctx) {
        ctx.status(200);
        ctx.result("OK");
    }

    /**
     * Generates a new lobby and returns either its code as plain text or JSON
     * ({@code {"lobby", "tableToken", "expiresAt"}}) when {@code format=json}.
     */
    public static void createNewLobby(Context ctx) {
        removeInactiveLobbies();

        String newCode = generateCode();
        while (codeToLobby.containsKey(newCode)) {
            newCode = generateCode();
        }

        Lobby lobby = new Lobby();
        GameMode requestedMode = GameMode.fromStringOrDefault(ctx.queryParam(PARAM_MODE));
        lobby.setGameMode(requestedMode);
        attachPersistenceCallback(newCode, lobby);
        codeToLobby.put(newCode, lobby);
        persistLobbyAsync(newCode, lobby);

        logger.info("New lobby created: " + newCode + " (mode=" + requestedMode + ")");

        String format = ctx.queryParam(PARAM_FORMAT);
        if ("json".equalsIgnoreCase(format)) {
            JSONObject resp = new JSONObject();
            resp.put("lobby", newCode);
            resp.put("tableToken", lobby.getTableSessionToken());
            resp.put("expiresAt", lobby.getTimeout());
            resp.put("gameMode", lobby.getGameMode().toString());
            ctx.status(200);
            ctx.contentType("application/json");
            ctx.result(resp.toString());
        } else {
            ctx.status(200);
            ctx.result(newCode);
        }
    }

    /**
     * Checks whether a lobby exists and whether the caller can resume their session
     * (either as Center-of-Table via {@code tableToken} or as remote player via {@code name} + {@code token}).
     */
    public static void lobbyStatus(Context ctx) {
        String rawCode = ctx.queryParam(PARAM_LOBBY);
        String code = normalizeCode(rawCode);
        String tableToken = ctx.queryParam(PARAM_TABLE_TOKEN);
        String name = ctx.queryParam(PARAM_NAME);
        String token = ctx.queryParam(PARAM_TOKEN);

        JSONObject resp = new JSONObject();
        Lobby lobby = getOrLoadLobby(code);
        if (lobby == null) {
            resp.put("exists", false);
            resp.put("inGame", false);
            resp.put("canResume", false);
            resp.put("mode", "");
            resp.put("gameMode", GameMode.CLASSIC.toString());
            resp.put("lobby", code);
            resp.put("playerCount", 0);
            resp.put("expiresAt", 0L);
            resp.put("remainingMs", 0L);
            ctx.status(200);
            ctx.contentType("application/json");
            ctx.result(resp.toString());
            return;
        }

        synchronized (lobby) {
            long expiresAt = lobby.getTimeout();
            long remainingMs = Math.max(0L, expiresAt - System.currentTimeMillis());
            boolean inGame = lobby.isInGame();
            int playerCount = inGame ? lobby.game().getPlayerList().size() : lobby.getUserCount();

            String mode = "";
            boolean canResume = false;
            if (tableToken != null && !tableToken.isEmpty()) {
                mode = MODE_TABLE;
                canResume = lobby.isValidTableToken(tableToken);
            } else if (name != null && !name.isBlank()) {
                mode = "remote";
                canResume = lobby.canReconnectRemoteUser(name, token);
            } else {
                canResume = !inGame && !lobby.isFull();
            }

            resp.put("exists", true);
            resp.put("inGame", inGame);
            resp.put("canResume", canResume);
            resp.put("mode", mode);
            resp.put("gameMode", lobby.getGameMode().toString());
            resp.put("lobby", code);
            resp.put("playerCount", playerCount);
            resp.put("expiresAt", expiresAt);
            resp.put("remainingMs", remainingMs);
        }

        ctx.status(200);
        ctx.contentType("application/json");
        ctx.result(resp.toString());
    }

    /**
     * Determines whether a remote login (or reconnect with optional {@code token}) is valid.
     */
    public static void checkLogin(Context ctx) {
        String rawCode = ctx.queryParam(PARAM_LOBBY);
        String name = ctx.queryParam(PARAM_NAME);
        String token = ctx.queryParam(PARAM_TOKEN);
        if (rawCode == null || rawCode.isBlank() || name == null || name.isBlank()) {
            ctx.status(400);
            ctx.result("Lobby and name must be specified.");
            return;
        }

        Lobby lobby = getOrLoadLobby(rawCode);
        if (lobby == null) {
            ctx.status(404);
            ctx.result("No such lobby found.");
            return;
        }

        synchronized (lobby) {
            if (lobby.canReconnectRemoteUser(name, token)) {
                ctx.status(200);
                ctx.result("Login request valid (re-joining).");
            } else if (lobby.isInGame()) {
                ctx.status(488);
                ctx.result("The lobby is currently in a game.");
            } else if (lobby.hasUserWithName(name)) {
                ctx.status(403);
                ctx.result("There is already a user with the name '" + name + "' in the lobby.");
            } else if (lobby.isFull()) {
                ctx.status(489);
                ctx.result("The lobby is currently full.");
            } else {
                ctx.status(200);
                ctx.result("Login request valid.");
            }
        }
    }

    private static String generateCode() {
        StringBuilder builder = new StringBuilder();
        while (builder.length() < CODE_LENGTH) {
            int index = (int) (Math.random() * CODE_CHARACTERS.length());
            builder.append(CODE_CHARACTERS.charAt(index));
        }
        return builder.toString();
    }
    // </editor-fold>

    /////// Websocket Handling
    // <editor-fold desc="Websocket Handling">

    private static void onWebsocketConnect(WsConnectContext ctx) {
        String rawCode = ctx.queryParam(PARAM_LOBBY);
        String mode = ctx.queryParam(PARAM_MODE);

        if (rawCode == null || rawCode.isBlank()) {
            ctx.session.close(StatusCode.PROTOCOL, "Must have the '" + PARAM_LOBBY + "' parameter.");
            return;
        }

        String code = normalizeCode(rawCode);
        Lobby lobby = getOrLoadLobby(code);
        if (lobby == null) {
            logger.debug("WS connect failed: lobby '{}' does not exist.", code);
            ctx.session.close(StatusCode.PROTOCOL, "The lobby '" + code + "' does not exist.");
            return;
        }

        if (MODE_TABLE.equalsIgnoreCase(mode)) {
            handleTableConnect(ctx, code, lobby);
            return;
        }

        String name = ctx.queryParam(PARAM_NAME);
        String token = ctx.queryParam(PARAM_TOKEN);
        if (name == null || name.isBlank()) {
            ctx.session.close(StatusCode.PROTOCOL, "Lobby and name must be specified.");
            return;
        }

        synchronized (lobby) {
            boolean canReconnect = lobby.canReconnectRemoteUser(name, token);
            if (!canReconnect) {
                if (lobby.isInGame()) {
                    ctx.session.close(StatusCode.PROTOCOL, "The lobby " + code + " is currently in a game.");
                    return;
                } else if (lobby.hasUserWithName(name)) {
                    ctx.session.close(StatusCode.PROTOCOL,
                            "A user with the name " + name + " is already in the lobby.");
                    return;
                } else if (lobby.isFull()) {
                    ctx.session.close(StatusCode.PROTOCOL, "The lobby " + code + " is currently full.");
                    return;
                }
            }

            ctx.enableAutomaticPings();
            if (canReconnect) {
                WsContext stale = lobby.detachStaleUserSocket(name);
                if (stale != null && !ctx.equals(stale)) {
                    userToLobby.remove(stale);
                    safeClose(stale, StatusCode.NORMAL, "Session resumed on another connection.");
                }
            }
            lobby.addUser(ctx, name, token);
            userToLobby.put(ctx, lobby);
            lobby.resetTimeout();
            lobby.updateAllUsers();
            persistLobbyAsync(code, lobby);
        }
    }

    private static void handleTableConnect(WsConnectContext ctx, String code, Lobby lobby) {
        String tableToken = ctx.queryParam(PARAM_TABLE_TOKEN);
        synchronized (lobby) {
            if (!lobby.isValidTableToken(tableToken)) {
                logger.debug("WS table connect failed for lobby '{}': invalid tableToken.", code);
                ctx.session.close(StatusCode.PROTOCOL, "Invalid table session token.");
                return;
            }
            ctx.enableAutomaticPings();
            WsContext previous = lobby.setTableConnection(ctx);
            if (previous != null && !ctx.equals(previous)) {
                tableConnections.remove(previous);
                safeClose(previous, StatusCode.NORMAL, "Table connection resumed elsewhere.");
            }
            tableConnections.put(ctx, lobby);
            lobby.resetTimeout();
            lobby.updateTable();
            persistLobbyAsync(code, lobby);
        }
    }

    private static void onWebSocketMessage(WsMessageContext ctx) {
        JSONObject message;
        try {
            message = new JSONObject(ctx.message());
        } catch (JSONException e) {
            sendError(ctx, "Formato de mensaje inválido.");
            return;
        }

        String command = message.optString(PARAM_COMMAND, "").trim();
        String lobbyCode = normalizeCode(message.optString(PARAM_LOBBY, ""));
        if (command.isEmpty() || lobbyCode.isEmpty()) {
            sendError(ctx, "Faltan parámetros requeridos (lobby o command).");
            return;
        }

        Lobby lobby = getOrLoadLobby(lobbyCode);
        if (lobby == null) {
            sendError(ctx, "La sala no existe o ha expirado.");
            return;
        }

        boolean isTableSocket = tableConnections.get(ctx) == lobby;
        String name = message.optString(PARAM_NAME, "");
        String tableToken = message.optString(PARAM_TABLE_TOKEN, "");

        synchronized (lobby) {
            // Verify connection authorization without abruptly closing the WS
            if (isTableSocket) {
                if (!lobby.isTableConnection(ctx)) {
                    sendError(ctx, "Esta conexión ya no es el tablero activo de la mesa.");
                    return;
                }
                if (!COMMAND_PING.equals(command) && !lobby.isValidTableToken(tableToken)) {
                    sendError(ctx, "Token de mesa inválido.");
                    return;
                }
            } else {
                if (name.isEmpty() || !lobby.hasUser(ctx, name)) {
                    sendError(ctx, "El usuario no pertenece a la sala " + lobbyCode + ".");
                    return;
                }
            }

            lobby.resetTimeout();

            boolean updateUsers = true;
            boolean sendOKMessage = true;
            boolean shouldPersist = true;

            try {
                switch (command) {
                    case COMMAND_PING:
                        sendOKMessage = false;
                        updateUsers = false;
                        shouldPersist = false;
                        JSONObject pong = new JSONObject();
                        pong.put(PARAM_PACKET_TYPE, PACKET_PONG);
                        ctx.send(pong.toString());
                        break;

                    case COMMAND_GET_STATE:
                        updateUsers = false;
                        shouldPersist = false;
                        if (isTableSocket) {
                            lobby.updateTable();
                        } else {
                            lobby.updateUser(ctx, name);
                        }
                        break;

                    // ===== Table-Mode Management Commands =====

                    case COMMAND_ADD_LOCAL_PLAYER: {
                        requireTableSocket(isTableSocket);
                        String playerName = message.optString(PARAM_TARGET, "");
                        if (playerName.isEmpty()) {
                            playerName = message.optString("playerName", message.optString(PARAM_NAME, ""));
                        }
                        String pin = message.optString(PARAM_PIN, "");
                        String icon = message.optString(PARAM_ICON, "");
                        lobby.addLocalPlayer(playerName, pin, icon);
                        break;
                    }

                    case COMMAND_REMOVE_LOCAL_PLAYER: {
                        requireTableSocket(isTableSocket);
                        String target = message.optString(PARAM_TARGET, "");
                        if (!lobby.removeLocalPlayer(target)) {
                            sendError(ctx, "Jugador local no encontrado: " + target);
                            return;
                        }
                        break;
                    }

                    case COMMAND_SELECT_LOCAL_ICON: {
                        requireTableSocket(isTableSocket);
                        String target = message.optString(PARAM_TARGET, "");
                        String iconId = message.optString(PARAM_ICON, "");
                        if (!lobby.trySetLocalPlayerIcon(target, iconId)) {
                            sendError(ctx, "No se pudo asignar el retrato seleccionado.");
                            return;
                        }
                        break;
                    }

                    case COMMAND_KICK_PLAYER: {
                        if (!isTableSocket && !name.equals(lobby.getHostName())) {
                            sendError(ctx, "Solo la mesa o el anfitrión pueden quitar jugadores.");
                            return;
                        }
                        String target = message.optString(PARAM_TARGET, "");
                        WsContext kickedCtx = lobby.kickPlayer(target);
                        if (kickedCtx != null) {
                            userToLobby.remove(kickedCtx);
                            safeClose(kickedCtx, StatusCode.NORMAL, "Fuiste removido de la sala.");
                        }
                        break;
                    }

                    case COMMAND_UNLOCK_PLAYER: {
                        requireTableSocket(isTableSocket);
                        sendOKMessage = false;
                        updateUsers = false;
                        shouldPersist = false;
                        String target = message.optString(PARAM_TARGET, "");
                        String pin = message.optString(PARAM_PIN, "");
                        if (!lobby.isInGame()) {
                            sendError(ctx, "La partida aún no ha comenzado.");
                            return;
                        }
                        if (!lobby.isLocalPlayer(target) || !lobby.game().hasPlayer(target)) {
                            sendPinError(ctx, target, "Jugador no encontrado en la mesa.", false);
                            return;
                        }
                        if (lobby.isPinRateLimited(target)) {
                            sendPinError(ctx, target,
                                    "Demasiados intentos fallidos. Espera 30 segundos.", true);
                            return;
                        }
                        String unlockToken = lobby.unlockLocalPlayer(target, pin);
                        if (unlockToken == null) {
                            boolean limited = lobby.isPinRateLimited(target);
                            String errMsg = limited
                                    ? "Demasiados intentos fallidos. Espera 30 segundos."
                                    : "PIN incorrecto. Intenta de nuevo.";
                            sendPinError(ctx, target, errMsg, limited);
                            return;
                        }
                        JSONObject privateView = GameToJSONConverter.convertPrivateView(lobby, target, unlockToken);
                        ctx.send(privateView.toString());
                        break;
                    }

                    case COMMAND_ACK_ROLE_REVEAL: {
                        requireTableSocket(isTableSocket);
                        String actor = message.optString(PARAM_ACTOR, message.optString(PARAM_TARGET, ""));
                        String unlockToken = message.optString(PARAM_UNLOCK_TOKEN, "");
                        if (!lobby.validateUnlockToken(actor, unlockToken)) {
                            sendPinError(ctx, actor,
                                    "Sesión privada expirada. Ingresa tu PIN nuevamente.", false);
                            return;
                        }
                        lobby.ackRoleReveal(actor);
                        lobby.lockTable();
                        break;
                    }

                    case COMMAND_LOCK_TABLE: {
                        requireTableSocket(isTableSocket);
                        updateUsers = false;
                        shouldPersist = false;
                        lobby.lockTable();
                        break;
                    }

                    // ===== Shared Lobby Commands =====

                    case COMMAND_START_GAME:
                        lobby.startNewGame();
                        break;

                    case COMMAND_SET_GAME_MODE: {
                        if (!isTableSocket && !name.equals(lobby.getHostName())) {
                            sendError(ctx, "Solo la mesa o el anfitrión pueden cambiar el modo de juego.");
                            return;
                        }
                        String rawMode = message.optString(PARAM_MODE, "");
                        if (rawMode.isBlank()) {
                            sendError(ctx, "Debes indicar el modo de juego (CLASSIC o EPIC).");
                            return;
                        }
                        GameMode parsedMode = GameMode.parseStrict(rawMode);
                        lobby.setGameMode(parsedMode);
                        break;
                    }

                    case COMMAND_SELECT_ICON:
                        if (isTableSocket) {
                            String target = message.optString(PARAM_TARGET, "");
                            String iconId = message.optString(PARAM_ICON, "");
                            if (!lobby.trySetLocalPlayerIcon(target, iconId)) {
                                sendError(ctx, "No se pudo asignar el retrato seleccionado.");
                                return;
                            }
                        } else {
                            lobby.trySetUserIcon(message.getString(PARAM_ICON), ctx);
                        }
                        break;

                    // ===== Gameplay Commands (Remote or PIN-delegated Table Mode) =====

                    case COMMAND_NOMINATE_CHANCELLOR: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().nominateChancellor(message.getString(PARAM_TARGET));
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_VOTE: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        boolean vote = message.getBoolean(PARAM_VOTE);
                        lobby.game().registerVote(actor, vote);
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_PRESIDENT_CHOICE: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        int discard = message.getInt(PARAM_CHOICE);
                        lobby.game().presidentDiscardPolicy(discard);
                        if (isTableSocket) {
                            if (lobby.game().getState() == GameState.LEGISLATIVE_PRESIDENT) {
                                // EMERGENCY_DRAW (4 -> 3): stay unlocked so President discards the 2nd card cleanly
                                String unlockToken = message.optString(PARAM_UNLOCK_TOKEN, "");
                                JSONObject refreshed = GameToJSONConverter.convertPrivateView(lobby, actor, unlockToken);
                                ctx.send(refreshed.toString());
                            } else {
                                lobby.lockTable();
                            }
                        }
                        break;
                    }

                    case COMMAND_REGISTER_CHANCELLOR_CHOICE: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsChancellor(actor, lobby);
                        int enact = message.getInt(PARAM_CHOICE);
                        lobby.game().chancellorEnactPolicy(enact);
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_CHANCELLOR_VETO: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsChancellor(actor, lobby);
                        lobby.game().chancellorVeto();
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_PRESIDENT_VETO: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        boolean veto = message.getBoolean(PARAM_VETO);
                        lobby.game().presidentialVeto(veto);
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_EXECUTION: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().executePlayer(message.getString(PARAM_TARGET));
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_SPECIAL_ELECTION: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().electNextPresident(message.getString(PARAM_TARGET));
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_GET_INVESTIGATION: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        String invTarget = message.getString(PARAM_TARGET);
                        Identity id = lobby.game().investigatePlayer(invTarget);

                        JSONObject invPacket = new JSONObject();
                        invPacket.put(PARAM_PACKET_TYPE, PACKET_INVESTIGATION);
                        invPacket.put(PARAM_INVESTIGATION, id == Identity.FASCIST ? FASCIST : LIBERAL);
                        invPacket.put(PARAM_TARGET, invTarget);
                        if (isTableSocket) {
                            invPacket.put(PARAM_ACTOR, actor);
                        }
                        ctx.send(invPacket.toString());

                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_PEEK: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().endPeek();
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_BAN_CHANCELLOR: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().banChancellor(message.getString(PARAM_TARGET));
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_BLUE_AUDIT: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        int choice = message.getInt(PARAM_CHOICE);
                        lobby.game().resolveBlueAudit(choice);
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_BLUE_IMMUNITY: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().grantImmunity(message.getString(PARAM_TARGET));
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_REGISTER_DECLARATION: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        String claim = message.getString(PARAM_CLAIM);
                        lobby.game().registerDeclaration(actor, claim);
                        if (isTableSocket) {
                            if (actor.equals(lobby.game().getCurrentPresident())
                                    && lobby.game().getState() == GameState.POST_LEGISLATIVE) {
                                // Keep President unlocked so they can immediately click end-term without re-entering PIN
                                String unlockToken = message.optString(PARAM_UNLOCK_TOKEN, "");
                                JSONObject refreshed = GameToJSONConverter.convertPrivateView(lobby, actor, unlockToken);
                                ctx.send(refreshed.toString());
                            } else {
                                lobby.lockTable();
                            }
                        }
                        break;
                    }

                    case COMMAND_SWEAR_OATH: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        String rawAlliance = message.getString(PARAM_ALLIANCE).trim().toUpperCase();
                        Identity alliance = Identity.valueOf(rawAlliance);
                        lobby.game().swearInfiltratorOath(actor, alliance);
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    case COMMAND_END_TERM: {
                        String actor = resolveGameplayActor(ctx, lobby, isTableSocket, name, message);
                        if (actor == null) {
                            return;
                        }
                        verifyIsPresident(actor, lobby);
                        lobby.game().endPresidentialTerm();
                        if (isTableSocket) {
                            lobby.lockTable();
                        }
                        break;
                    }

                    default:
                        sendError(ctx, "Comando no reconocido: " + command);
                        return;
                }

                if (sendOKMessage) {
                    JSONObject okMsg = new JSONObject();
                    okMsg.put(PARAM_PACKET_TYPE, PACKET_OK);
                    ctx.send(okMsg.toString());
                }

            } catch (RuntimeException e) {
                logger.warn("Command '{}' failed in lobby '{}': {}", command, lobbyCode, e.getMessage());
                sendError(ctx, e.getMessage() != null ? e.getMessage() : "Error al ejecutar el comando.");
                return;
            }

            if (updateUsers) {
                lobby.updateAllUsers();
            }
            if (shouldPersist) {
                persistLobbyAsync(lobbyCode, lobby);
            }
        }
    }

    private static void requireTableSocket(boolean isTableSocket) {
        if (!isTableSocket) {
            throw new IllegalStateException("Este comando solo está disponible en Modo Mesa.");
        }
    }

    /**
     * Resolves and authenticates the acting player for gameplay commands.
     * In table mode, verifies {@code actor} + {@code unlockToken}; if invalid,
     * sends {@code pin-error} without closing the socket and returns {@code null}.
     */
    private static String resolveGameplayActor(
            WsMessageContext ctx, Lobby lobby, boolean isTableSocket, String remoteName, JSONObject message) {
        if (!lobby.isInGame()) {
            sendError(ctx, "No hay una partida activa en esta sala.");
            return null;
        }
        if (isTableSocket) {
            String actor = message.optString(PARAM_ACTOR, "");
            String unlockToken = message.optString(PARAM_UNLOCK_TOKEN, "");
            if (!lobby.validateUnlockToken(actor, unlockToken)) {
                sendPinError(ctx, actor,
                        "Sesión privada expirada o inválida. Vuelve a ingresar tu PIN.", false);
                return null;
            }
            return actor;
        }
        return remoteName;
    }

    private static void sendPinError(WsContext ctx, String target, String errorMessage, boolean rateLimited) {
        JSONObject err = new JSONObject();
        err.put(PARAM_PACKET_TYPE, PACKET_PIN_ERROR);
        if (target != null) {
            err.put(PARAM_TARGET, target);
        }
        err.put("message", errorMessage);
        err.put("rateLimited", rateLimited);
        safeSend(ctx, err.toString());
    }

    private static void sendError(WsContext ctx, String errorMessage) {
        JSONObject err = new JSONObject();
        err.put(PARAM_PACKET_TYPE, PACKET_ERROR);
        err.put("message", errorMessage);
        safeSend(ctx, err.toString());
    }

    private static void safeSend(WsContext ctx, String text) {
        try {
            if (ctx != null && ctx.session != null && ctx.session.isOpen()) {
                ctx.send(text);
            }
        } catch (Exception e) {
            logger.debug("Failed sending websocket error payload: {}", e.getMessage());
        }
    }

    private static void safeClose(WsContext ctx, int statusCode, String reason) {
        try {
            if (ctx != null && ctx.session != null && ctx.session.isOpen()) {
                ctx.session.close(statusCode, reason);
            }
        } catch (Exception e) {
            logger.debug("Ignoring close error: {}", e.getMessage());
        }
    }

    private static void verifyIsPresident(String name, Lobby lobby) {
        if (name == null || !name.equals(lobby.game().getCurrentPresident())) {
            throw new IllegalStateException("El jugador '" + name + "' no es el presidente actual.");
        }
    }

    private static void verifyIsChancellor(String name, Lobby lobby) {
        if (name == null || !name.equals(lobby.game().getCurrentChancellor())) {
            throw new IllegalStateException("El jugador '" + name + "' no es el canciller actual.");
        }
    }

    private static void onWebSocketClose(WsCloseContext ctx) {
        if (tableConnections.containsKey(ctx)) {
            Lobby lobby = tableConnections.remove(ctx);
            if (lobby != null) {
                synchronized (lobby) {
                    lobby.removeTableConnection(ctx);
                }
            }
        }

        if (userToLobby.containsKey(ctx)) {
            Lobby lobby = userToLobby.remove(ctx);
            if (lobby != null) {
                synchronized (lobby) {
                    if (lobby.hasUser(ctx)) {
                        lobby.removeUser(ctx);
                        lobby.updateAllUsers();
                    }
                }
                // Persist updated lobby state if still tracked
                for (Map.Entry<String, Lobby> entry : codeToLobby.entrySet()) {
                    if (entry.getValue() == lobby) {
                        persistLobbyAsync(entry.getKey(), lobby);
                        break;
                    }
                }
            }
        }
    }
    // </editor-fold>
}
