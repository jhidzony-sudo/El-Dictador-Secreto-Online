package server.util;

import game.CpuPlayer;
import game.GameMode;
import game.GameState;
import game.SecretHitlerGame;
import io.javalin.websocket.WsContext;
import org.json.JSONArray;
import org.json.JSONObject;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import server.SecretHitlerServer;

import java.io.IOException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;
import java.util.Map.Entry;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.stream.Collectors;

/**
 * A Lobby holds players (both remote websocket connections and local tabletop
 * players protected by 4-digit PINs) along with the active {@link SecretHitlerGame}.
 *
 * <p>Supports remote mode, Center-of-Table mode ({@code mode=table}), and mixed
 * mode simultaneously, with a 15-minute inactivity TTL and full serialization
 * support for Firestore persistence across Cloud Run cold starts.
 */
public class Lobby implements Serializable {

    private static final long serialVersionUID = 3L;

    public static final String DICTATOR_NAME = "Hitler";

    public static final String[] DICTATOR_NAMES = {
            DICTATOR_NAME
    };

    private static final String[] LATIN_BOT_NAMES = {
            "Bolívar", "Juárez", "San Martín", "Martí", "Hidalgo",
            "Morelos", "Sucre", "O'Higgins", "Miranda", "Artigas"
    };

    public static final int MAX_PORTRAIT_ID = 20;
    public static final int MAX_NAME_LENGTH = 12;
    public static final long UNLOCK_TTL_MS = 120_000L;
    public static final int PIN_MAX_ATTEMPTS = 5;
    public static final long PIN_RATE_LIMIT_WINDOW_MS = 30_000L;

    public static long LOBBY_TIMEOUT_DURATION_IN_MIN = 15;
    public static float CPU_ACTION_DELAY_IN_SEC = 4;

    static final String DEFAULT_ICON = "p_default";

    private static final Logger logger = LoggerFactory.getLogger(Lobby.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int MAX_TIMER_SCHEDULING_ATTEMPTS = 2;

    // ==================== Persistent (Serializable) State ====================

    private SecretHitlerGame game;

    /** Ordered list/queue of all human players currently in the lobby (local + remote, including temporarily disconnected). */
    private final ConcurrentLinkedQueue<String> activeUsernames;

    /** Human players participating in the current match. */
    private final Set<String> usersInGame;

    /** Player name -> portrait id (e.g. "p1".."p20" or "p_default"). Includes bots while in game. */
    private final ConcurrentHashMap<String, String> usernameToIcon;

    /** Remembers preferred portraits for players across reconnects/rematches. */
    private final ConcurrentHashMap<String, String> usernameToPreferredIcon;

    private Set<CpuPlayer> cpuPlayers;
    private long timeout;

    /** Secret session token authenticating the Center-of-Table device. */
    private final String tableSessionToken;

    /** Ordered list of local table player names (using 4-digit PIN privacy). */
    private final List<String> localPlayers;

    /** Local player name -> salted SHA-256 hex digest of PIN. */
    private final ConcurrentHashMap<String, String> localPlayerPinHashes;

    /** Local player name -> random salt hex string. */
    private final ConcurrentHashMap<String, String> localPlayerPinSalts;

    /** Remote player name -> reconnect session token. */
    private final ConcurrentHashMap<String, String> playerSessionTokens;

    /** Local players who have not yet viewed and acknowledged their role at the start of the current match. */
    private final Set<String> unseenRolePlayers;

    /** Server-selected dictator character name (always Hitler). */
    private String dictatorName;

    /** Selected game ruleset for the next/active match (CLASSIC or EPIC). */
    private GameMode gameMode;

    // ==================== Transient (Runtime-Only) State ====================

    transient private ConcurrentHashMap<WsContext, String> userToUsername;
    transient private WsContext tableConnection;
    transient private Set<String> disconnectedPlayers;
    transient private String activeUnlockedPlayer;
    transient private String activeUnlockToken;
    transient private long activeUnlockExpiresAt;
    transient private ConcurrentHashMap<String, List<Long>> failedPinAttempts;
    transient private Timer cpuTickTimer;
    transient private Runnable onStateChangedCallback;

    /**
     * Constructs a new Lobby with a 15-minute TTL and a fresh random table session token.
     */
    public Lobby() {
        this.activeUsernames = new ConcurrentLinkedQueue<>();
        this.usersInGame = new ConcurrentSkipListSet<>();
        this.usernameToIcon = new ConcurrentHashMap<>();
        this.usernameToPreferredIcon = new ConcurrentHashMap<>();
        this.cpuPlayers = new ConcurrentSkipListSet<>();
        this.tableSessionToken = generateRandomHexToken(12); // 24 hex chars
        this.localPlayers = new ArrayList<>();
        this.localPlayerPinHashes = new ConcurrentHashMap<>();
        this.localPlayerPinSalts = new ConcurrentHashMap<>();
        this.playerSessionTokens = new ConcurrentHashMap<>();
        this.unseenRolePlayers = new ConcurrentSkipListSet<>();
        this.dictatorName = DICTATOR_NAME;
        this.gameMode = GameMode.CLASSIC;

        initTransientFields();
        resetTimeout();
    }

    private void initTransientFields() {
        this.userToUsername = new ConcurrentHashMap<>();
        this.tableConnection = null;
        this.disconnectedPlayers = ConcurrentHashMap.newKeySet();
        this.activeUnlockedPlayer = null;
        this.activeUnlockToken = null;
        this.activeUnlockExpiresAt = 0L;
        this.failedPinAttempts = new ConcurrentHashMap<>();
        this.cpuTickTimer = new Timer("lobby-cpu-tick", true);
        this.onStateChangedCallback = null;
    }

    private void readObject(java.io.ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        initTransientFields();
        this.dictatorName = DICTATOR_NAME;
        if (this.gameMode == null) {
            this.gameMode = GameMode.CLASSIC;
        }

        // After deserialization (e.g. Cloud Run cold start), no remote websockets are open yet.
        // Mark all non-local human players as disconnected so their seats stay reserved for 15 min.
        for (String name : activeUsernames) {
            if (!localPlayers.contains(name)) {
                disconnectedPlayers.add(name);
            }
        }
        if (usersInGame != null) {
            for (String name : usersInGame) {
                if (!localPlayers.contains(name)) {
                    disconnectedPlayers.add(name);
                    if (!activeUsernames.contains(name)) {
                        activeUsernames.add(name);
                    }
                }
            }
        }
    }

    // ==================== Timeout & Lifecycle ====================

    /**
     * Resets the internal timeout for this lobby to 15 minutes from now.
     */
    synchronized public void resetTimeout() {
        long msPerMinute = 1000L * 60L;
        timeout = System.currentTimeMillis() + msPerMinute * LOBBY_TIMEOUT_DURATION_IN_MIN;
    }

    synchronized public long getTimeout() {
        return timeout;
    }

    /** Package-private helper for unit tests to test expiration without sleeping. */
    synchronized void setTimeout(long timeoutMs) {
        this.timeout = timeoutMs;
    }

    /**
     * Returns whether the lobby has timed out.
     */
    synchronized public boolean hasTimedOut() {
        return timeout <= System.currentTimeMillis();
    }

    synchronized public void setOnStateChangedCallback(Runnable callback) {
        this.onStateChangedCallback = callback;
    }

    private void notifyStateChanged() {
        Runnable cb = this.onStateChangedCallback;
        if (cb != null) {
            try {
                cb.run();
            } catch (Exception e) {
                logger.warn("Error in lobby state change callback: {}", e.getMessage());
            }
        }
    }

    // ==================== Table Session & Connection ====================

    public String getTableSessionToken() {
        return tableSessionToken;
    }

    synchronized public boolean isValidTableToken(String token) {
        if (token == null || token.isEmpty() || tableSessionToken == null) {
            return false;
        }
        return MessageDigest.isEqual(
                tableSessionToken.getBytes(StandardCharsets.UTF_8),
                token.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Attaches a websocket as the Center-of-Table connection.
     *
     * @return the previous table connection if one was replaced, or {@code null}.
     */
    synchronized public WsContext setTableConnection(WsContext ctx) {
        WsContext previous = this.tableConnection;
        this.tableConnection = ctx;
        return Objects.equals(previous, ctx) ? null : previous;
    }

    synchronized public boolean isTableConnection(WsContext ctx) {
        return ctx != null && Objects.equals(ctx, this.tableConnection);
    }

    synchronized public WsContext getTableConnection() {
        return this.tableConnection;
    }

    synchronized public void removeTableConnection(WsContext ctx) {
        if (ctx != null && Objects.equals(ctx, this.tableConnection)) {
            this.tableConnection = null;
            lockTable();
        }
    }

    /**
     * Returns all open websocket connections associated with this lobby (remote players + table).
     */
    synchronized public Set<WsContext> getConnections() {
        Set<WsContext> all = new HashSet<>(userToUsername.keySet());
        if (tableConnection != null) {
            all.add(tableConnection);
        }
        return all;
    }

    // ==================== Observers ====================

    /**
     * Returns the list of usernames currently in the lobby or game. Includes
     * bot names if the game is running and has bots.
     */
    synchronized public List<String> getUserNames() {
        if (game != null) {
            return game.getPlayerList().stream()
                    .map(player -> player.getUsername())
                    .collect(Collectors.toList());
        } else {
            return new ArrayList<>(activeUsernames);
        }
    }

    synchronized public List<String> getActiveUsernames() {
        return new ArrayList<>(activeUsernames);
    }

    synchronized public String getHostName() {
        return activeUsernames.peek();
    }

    synchronized public List<String> getLocalPlayers() {
        return new ArrayList<>(localPlayers);
    }

    synchronized public boolean isLocalPlayer(String name) {
        return name != null && localPlayers.contains(name);
    }

    synchronized public List<String> getUnseenRolePlayers() {
        List<String> ordered = new ArrayList<>();
        for (String name : localPlayers) {
            if (unseenRolePlayers.contains(name)) {
                ordered.add(name);
            }
        }
        return ordered;
    }

    synchronized public boolean needsRoleReveal(String name) {
        return name != null && unseenRolePlayers.contains(name);
    }

    synchronized public List<String> getDisconnectedPlayers() {
        List<String> ordered = new ArrayList<>();
        for (String name : activeUsernames) {
            if (disconnectedPlayers.contains(name)) {
                ordered.add(name);
            }
        }
        return ordered;
    }

    synchronized public boolean isDisconnected(String name) {
        return name != null && disconnectedPlayers.contains(name);
    }

    synchronized public String getDictatorName() {
        return DICTATOR_NAME;
    }

    synchronized public GameMode getGameMode() {
        return gameMode != null ? gameMode : GameMode.CLASSIC;
    }

    synchronized public void setGameMode(GameMode mode) {
        if (isInGame()) {
            throw new IllegalStateException("No se puede cambiar el modo de juego durante una partida.");
        }
        this.gameMode = mode != null ? mode : GameMode.CLASSIC;
        resetTimeout();
    }

    synchronized public Map<String, String> getUsernameToIconMap() {
        return new HashMap<>(usernameToIcon);
    }

    synchronized public String getPlayerSessionToken(String name) {
        return name == null ? null : playerSessionTokens.get(name);
    }

    synchronized public String getActiveUnlockedPlayer() {
        if (activeUnlockedPlayer != null && System.currentTimeMillis() < activeUnlockExpiresAt) {
            return activeUnlockedPlayer;
        }
        return null;
    }

    synchronized public Set<CpuPlayer> getCpuPlayers() {
        return Collections.unmodifiableSet(new HashSet<>(cpuPlayers));
    }

    synchronized public int getUserCount() {
        return activeUsernames.size();
    }

    synchronized public boolean isFull() {
        return activeUsernames.size() >= SecretHitlerGame.MAX_PLAYERS;
    }

    // ==================== Remote User Management ====================

    synchronized public boolean hasUser(WsContext context) {
        return context != null && userToUsername.containsKey(context);
    }

    synchronized public boolean hasUser(WsContext context, String name) {
        return context != null && name != null
                && userToUsername.containsKey(context)
                && userToUsername.get(context).equals(name);
    }

    synchronized public boolean hasConnectedRemoteUser(String name) {
        return name != null && userToUsername.containsValue(name);
    }

    /**
     * Returns true if any player (local, connected remote, or reserved disconnected remote)
     * holds the given username in this lobby.
     */
    synchronized public boolean hasUserWithName(String name) {
        return name != null && (activeUsernames.contains(name) || userToUsername.containsValue(name));
    }

    /**
     * Checks if a user can be added back to the lobby while a game is running.
     */
    synchronized public boolean canAddUserDuringGame(String name) {
        return canReconnectRemoteUser(name, null);
    }

    /**
     * Determines whether a remote user can reconnect to their existing seat
     * (either in lobby or mid-game) during the 15-minute persistence window.
     */
    synchronized public boolean canReconnectRemoteUser(String name, String token) {
        if (name == null || name.isBlank() || isLocalPlayer(name)) {
            return false;
        }
        String storedToken = playerSessionTokens.get(name);
        boolean tokenProvided = token != null && !token.isEmpty();
        boolean tokenMatches = tokenProvided && storedToken != null
                && MessageDigest.isEqual(
                        storedToken.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8));

        // If a token was explicitly provided and we have a stored token, it must match.
        if (tokenProvided && storedToken != null && !tokenMatches) {
            return false;
        }

        // Case 1: Player is currently marked disconnected (in lobby or in game).
        if (disconnectedPlayers.contains(name)) {
            return true;
        }

        // Case 2: Player was in this game and has no active connection.
        if (isInGame() && usersInGame.contains(name) && !hasConnectedRemoteUser(name)) {
            return true;
        }

        // Case 3: Player still has a stale active socket, but presented their valid sessionToken to take over.
        if (hasConnectedRemoteUser(name) && tokenMatches) {
            return true;
        }

        return false;
    }

    /**
     * Detaches any existing stale websocket connection for a reconnecting remote user.
     */
    synchronized public WsContext detachStaleUserSocket(String name) {
        if (name == null) {
            return null;
        }
        for (Entry<WsContext, String> entry : userToUsername.entrySet()) {
            if (name.equals(entry.getValue())) {
                WsContext stale = entry.getKey();
                userToUsername.remove(stale);
                return stale;
            }
        }
        return null;
    }

    /**
     * Adds a remote player (or reconnects a disconnected one) without an explicit token.
     */
    synchronized public void addUser(WsContext context, String name) {
        addUser(context, name, null);
    }

    /**
     * Adds or reconnects a remote player websocket connection and returns their session token.
     */
    synchronized public String addUser(WsContext context, String name, String token) {
        if (context == null) {
            throw new IllegalArgumentException("Websocket context cannot be null.");
        }
        if (userToUsername.containsKey(context)) {
            throw new IllegalArgumentException("Duplicate websockets cannot be added to a lobby.");
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Username cannot be empty.");
        }
        if (isLocalPlayer(name)) {
            throw new IllegalArgumentException("A local table player already uses the name '" + name + "'.");
        }

        if (canReconnectRemoteUser(name, token)) {
            userToUsername.put(context, name);
            disconnectedPlayers.remove(name);
            if (!activeUsernames.contains(name)) {
                activeUsernames.add(name);
            }
            if (!usernameToIcon.containsKey(name)) {
                usernameToIcon.put(name, DEFAULT_ICON);
                if (usernameToPreferredIcon.containsKey(name)) {
                    trySetUserIcon(usernameToPreferredIcon.get(name), context);
                }
            }
            String sessionToken = playerSessionTokens.computeIfAbsent(name, k -> generateRandomHexToken(12));
            resetTimeout();
            return sessionToken;
        }

        if (isInGame()) {
            throw new IllegalArgumentException("Cannot add a new player to a lobby currently in a game.");
        }
        if (hasUserWithName(name)) {
            throw new IllegalArgumentException("Cannot add duplicate names.");
        }
        if (isFull()) {
            throw new IllegalArgumentException("Cannot add the player because the lobby is full.");
        }

        userToUsername.put(context, name);
        activeUsernames.add(name);
        disconnectedPlayers.remove(name);
        usernameToIcon.put(name, DEFAULT_ICON);
        if (usernameToPreferredIcon.containsKey(name)) {
            trySetUserIcon(usernameToPreferredIcon.get(name), context);
        }
        String sessionToken = generateRandomHexToken(12);
        playerSessionTokens.put(name, sessionToken);
        resetTimeout();
        return sessionToken;
    }

    /**
     * Handles a remote player disconnecting.
     *
     * <p>Unlike the legacy 3-second kick timer, this preserves the player's seat in
     * {@code activeUsernames} and their portrait in {@code usernameToIcon} for the full
     * 15-minute lobby TTL, marking them in {@code disconnectedPlayers} so they can
     * seamlessly reconnect after closing their browser or switching apps.
     */
    synchronized public void removeUser(WsContext context) {
        if (!hasUser(context)) {
            throw new IllegalArgumentException("Cannot remove a websocket that is not in the Lobby.");
        }
        String username = userToUsername.remove(context);
        if (username != null && !userToUsername.containsValue(username) && !isLocalPlayer(username)) {
            disconnectedPlayers.add(username);
        }
    }

    /**
     * Removes any player (local or remote, connected or disconnected) from the lobby
     * before a game starts.
     *
     * @return the kicked player's open websocket if they were connected remotely, else {@code null}.
     */
    synchronized public WsContext kickPlayer(String name) {
        if (isInGame()) {
            throw new IllegalStateException("No se puede expulsar jugadores durante una partida.");
        }
        if (name == null || !activeUsernames.contains(name)) {
            return null;
        }
        activeUsernames.remove(name);
        localPlayers.remove(name);
        localPlayerPinHashes.remove(name);
        localPlayerPinSalts.remove(name);
        disconnectedPlayers.remove(name);
        playerSessionTokens.remove(name);
        usernameToIcon.remove(name);
        unseenRolePlayers.remove(name);
        failedPinAttempts.remove(name);
        if (name.equals(activeUnlockedPlayer)) {
            lockTable();
        }
        resetTimeout();
        return detachStaleUserSocket(name);
    }

    // ==================== Local Tabletop Player & PIN Management ====================

    /**
     * Registers a local tabletop player protected by a 4-digit numeric PIN.
     */
    synchronized public void addLocalPlayer(String name, String pin, String iconId) {
        if (isInGame()) {
            throw new IllegalStateException("No se pueden agregar jugadores una vez iniciada la partida.");
        }
        if (isFull()) {
            throw new IllegalStateException("La sala está llena (máximo " + SecretHitlerGame.MAX_PLAYERS + " jugadores).");
        }
        if (name == null) {
            throw new IllegalArgumentException("El nombre del jugador es obligatorio.");
        }
        String trimmed = name.trim();
        if (trimmed.isEmpty() || trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "El nombre debe tener entre 1 y " + MAX_NAME_LENGTH + " caracteres.");
        }
        if (hasUserWithName(trimmed)) {
            throw new IllegalArgumentException("Ya existe un jugador llamado '" + trimmed + "' en la sala.");
        }
        if (pin == null || !pin.matches("^\\d{4}$")) {
            throw new IllegalArgumentException("El PIN debe ser exactamente 4 dígitos numéricos.");
        }

        String salt = generateRandomHexToken(16);
        String hash = hashPin(salt, pin);

        String assignedIcon = (iconId != null && isValidPortrait(iconId) && !isIconUsedByOther(iconId, trimmed))
                ? iconId
                : findFirstFreePortrait();

        localPlayers.add(trimmed);
        activeUsernames.add(trimmed);
        localPlayerPinSalts.put(trimmed, salt);
        localPlayerPinHashes.put(trimmed, hash);
        usernameToIcon.put(trimmed, assignedIcon);
        usernameToPreferredIcon.put(trimmed, assignedIcon);
        resetTimeout();
    }

    /**
     * Removes a local tabletop player before the match starts.
     *
     * @return {@code true} if the player was found and removed.
     */
    synchronized public boolean removeLocalPlayer(String name) {
        if (isInGame()) {
            throw new IllegalStateException("No se pueden quitar jugadores durante la partida.");
        }
        if (name == null || !localPlayers.contains(name)) {
            return false;
        }
        localPlayers.remove(name);
        activeUsernames.remove(name);
        usernameToIcon.remove(name);
        localPlayerPinHashes.remove(name);
        localPlayerPinSalts.remove(name);
        unseenRolePlayers.remove(name);
        failedPinAttempts.remove(name);
        if (name.equals(activeUnlockedPlayer)) {
            lockTable();
        }
        resetTimeout();
        return true;
    }

    /**
     * Updates the portrait icon for a local player if valid and unused across all players.
     */
    synchronized public boolean trySetLocalPlayerIcon(String name, String iconId) {
        if (name == null || !localPlayers.contains(name)) {
            return false;
        }
        if (!isValidPortrait(iconId)) {
            return false;
        }
        if (isIconUsedByOther(iconId, name)) {
            return false;
        }
        usernameToIcon.put(name, iconId);
        usernameToPreferredIcon.put(name, iconId);
        resetTimeout();
        return true;
    }

    /**
     * Returns whether the given local player is currently PIN rate-limited (5 failures in 30s).
     */
    synchronized public boolean isPinRateLimited(String name) {
        if (name == null) {
            return false;
        }
        List<Long> attempts = prunePinAttempts(name, System.currentTimeMillis());
        return attempts.size() >= PIN_MAX_ATTEMPTS;
    }

    /**
     * Attempts to unlock the private tabletop view for a local player with their 4-digit PIN.
     *
     * @return a fresh unlock token valid for 120 seconds, or {@code null} if invalid or rate-limited.
     */
    synchronized public String unlockLocalPlayer(String name, String pin) {
        if (name == null || pin == null || !localPlayers.contains(name)) {
            return null;
        }
        long now = System.currentTimeMillis();
        List<Long> attempts = prunePinAttempts(name, now);
        if (attempts.size() >= PIN_MAX_ATTEMPTS) {
            return null;
        }

        String salt = localPlayerPinSalts.get(name);
        String expectedHash = localPlayerPinHashes.get(name);
        if (salt == null || expectedHash == null) {
            return null;
        }

        boolean matches = false;
        if (pin.matches("^\\d{4}$")) {
            String candidateHash = hashPin(salt, pin);
            matches = MessageDigest.isEqual(
                    expectedHash.getBytes(StandardCharsets.UTF_8),
                    candidateHash.getBytes(StandardCharsets.UTF_8));
        }

        if (!matches) {
            attempts.add(now);
            failedPinAttempts.put(name, attempts);
            return null;
        }

        failedPinAttempts.remove(name);
        activeUnlockedPlayer = name;
        activeUnlockToken = generateRandomHexToken(12);
        activeUnlockExpiresAt = now + UNLOCK_TTL_MS;
        resetTimeout();
        return activeUnlockToken;
    }

    /**
     * Verifies that {@code actor} currently holds the active, unexpired {@code unlockToken}.
     */
    synchronized public boolean validateUnlockToken(String actor, String token) {
        if (actor == null || token == null
                || activeUnlockedPlayer == null || activeUnlockToken == null) {
            return false;
        }
        if (System.currentTimeMillis() >= activeUnlockExpiresAt) {
            lockTable();
            return false;
        }
        return actor.equals(activeUnlockedPlayer)
                && MessageDigest.isEqual(
                        activeUnlockToken.getBytes(StandardCharsets.UTF_8),
                        token.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * Immediately locks the tabletop private session, clearing the unlock token.
     */
    synchronized public void lockTable() {
        activeUnlockedPlayer = null;
        activeUnlockToken = null;
        activeUnlockExpiresAt = 0L;
    }

    /**
     * Marks a local player as having viewed and acknowledged their secret role for the current match.
     */
    synchronized public void ackRoleReveal(String name) {
        if (name != null) {
            unseenRolePlayers.remove(name);
            resetTimeout();
        }
    }

    /**
     * Computes the map of pending private actions for local tabletop players in the current state.
     *
     * <p>Players who have not yet acknowledged their initial role always receive
     * {@code "ROLE_REVEAL"} first. Once acknowledged, living local players receive their
     * turn-specific action code (e.g. {@code "VOTE"}, {@code "NOMINATE"}, {@code "PRESIDENT_CARDS"}, etc.).
     */
    synchronized public Map<String, String> getPendingLocalActions() {
        Map<String, String> pending = new LinkedHashMap<>();
        if (game == null || game.hasGameFinished()) {
            return pending;
        }

        GameState state = game.getState();
        String president = game.getCurrentPresident();
        String chancellor = game.getCurrentChancellor();

        for (String playerName : localPlayers) {
            if (!game.hasPlayer(playerName)) {
                continue;
            }
            if (unseenRolePlayers.contains(playerName)) {
                pending.put(playerName, "ROLE_REVEAL");
                continue;
            }
            if (!game.getPlayer(playerName).isAlive()) {
                continue;
            }

            switch (state) {
                case CHANCELLOR_NOMINATION:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "NOMINATE");
                    }
                    break;
                case CHANCELLOR_VOTING:
                    if (!game.hasPlayerVoted(playerName)) {
                        pending.put(playerName, "VOTE");
                    }
                    break;
                case LEGISLATIVE_PRESIDENT:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "PRESIDENT_CARDS");
                    }
                    break;
                case LEGISLATIVE_CHANCELLOR:
                    if (playerName.equals(chancellor)) {
                        pending.put(playerName, "CHANCELLOR_CARDS");
                    }
                    break;
                case LEGISLATIVE_PRESIDENT_VETO:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "PRESIDENT_VETO");
                    }
                    break;
                case PRESIDENTIAL_POWER_PEEK:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "PEEK");
                    }
                    break;
                case PRESIDENTIAL_POWER_INVESTIGATE:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "INVESTIGATE");
                    }
                    break;
                case PRESIDENTIAL_POWER_EXECUTION:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "EXECUTION");
                    }
                    break;
                case PRESIDENTIAL_POWER_ELECTION:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "SPECIAL_ELECTION");
                    }
                    break;
                case PRESIDENTIAL_POWER_BAN_CHANCELLOR:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "BAN_CHANCELLOR");
                    }
                    break;
                case PRESIDENTIAL_POWER_BLUE_AUDIT:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "BLUE_AUDIT");
                    }
                    break;
                case PRESIDENTIAL_POWER_BLUE_IMMUNITY:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "BLUE_IMMUNITY");
                    }
                    break;
                case POST_LEGISLATIVE:
                    if (playerName.equals(president)) {
                        pending.put(playerName, "END_TERM");
                    }
                    break;
                default:
                    break;
            }
        }
        return pending;
    }

    private List<Long> prunePinAttempts(String name, long now) {
        List<Long> existing = failedPinAttempts.get(name);
        if (existing == null || existing.isEmpty()) {
            return new ArrayList<>();
        }
        long cutoff = now - PIN_RATE_LIMIT_WINDOW_MS;
        List<Long> kept = new ArrayList<>();
        for (Long ts : existing) {
            if (ts != null && ts >= cutoff) {
                kept.add(ts);
            }
        }
        if (kept.isEmpty()) {
            failedPinAttempts.remove(name);
        } else {
            failedPinAttempts.put(name, kept);
        }
        return kept;
    }

    // ==================== Portraits / Icons ====================

    public static boolean isValidPortrait(String iconId) {
        if (iconId == null || !iconId.startsWith("p")) {
            return false;
        }
        try {
            int num = Integer.parseInt(iconId.substring(1));
            return num >= 1 && num <= MAX_PORTRAIT_ID && iconId.equals("p" + num);
        } catch (NumberFormatException e) {
            return false;
        }
    }

    private boolean isIconUsedByOther(String iconId, String exceptName) {
        if (iconId == null || DEFAULT_ICON.equals(iconId)) {
            return false;
        }
        for (Entry<String, String> entry : usernameToIcon.entrySet()) {
            String owner = entry.getKey();
            if (!owner.equals(exceptName) && iconId.equals(entry.getValue())) {
                // Only count icons owned by active human players or active CPUs.
                if (activeUsernames.contains(owner) || isCpuName(owner)) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isCpuName(String name) {
        for (CpuPlayer cpu : cpuPlayers) {
            if (cpu.myName.equals(name)) {
                return true;
            }
        }
        return false;
    }

    private String findFirstFreePortrait() {
        for (int i = 1; i <= MAX_PORTRAIT_ID; i++) {
            String candidate = "p" + i;
            if (!isIconUsedByOther(candidate, null)) {
                return candidate;
            }
        }
        return "p1";
    }

    /**
     * Attempts to set a remote player's icon to the given iconID if unused across all players.
     */
    synchronized public void trySetUserIcon(String iconID, WsContext user) {
        if (!hasUser(user)) {
            throw new IllegalArgumentException("User is not in this lobby.");
        }
        if (iconID == null) {
            return;
        }
        String username = userToUsername.get(user);
        if (!DEFAULT_ICON.equals(iconID)) {
            if (!isValidPortrait(iconID) || isIconUsedByOther(iconID, username)) {
                return;
            }
        }
        usernameToIcon.put(username, iconID);
        usernameToPreferredIcon.put(username, iconID);
    }

    // ==================== Broadcasts & CPU Loop ====================

    /**
     * Sends updated state to every connected remote user and to the Center-of-Table
     * connection (with a strictly sanitized public view), cleans up finished games,
     * and advances CPU players when appropriate.
     */
    synchronized public void updateAllUsers() {
        // 1. Broadcast to remote players
        for (Entry<WsContext, String> entry : new ArrayList<>(userToUsername.entrySet())) {
            updateUser(entry.getKey(), entry.getValue());
        }

        // 2. Broadcast sanitized public state to Center-of-Table device
        updateTable();

        // 3. Check if the game finished (after final victory broadcast with roles revealed)
        if (game != null && game.hasGameFinished()) {
            cleanupAfterGameFinished();
            notifyStateChanged();
            return;
        }

        // 4. Advance CPU players (wait for initial local role reveals to complete first)
        boolean didCpuAct = false;
        boolean didCpuUpdateState = false;
        if (isInGame() && unseenRolePlayers.isEmpty()) {
            for (CpuPlayer cpu : cpuPlayers) {
                cpu.update(game);
            }
            for (CpuPlayer cpu : cpuPlayers) {
                if (game.getState() == GameState.CHANCELLOR_VOTING) {
                    boolean stateUpdated = cpu.act(game);
                    if (stateUpdated) {
                        didCpuAct = true;
                        if (game.getState() != GameState.CHANCELLOR_VOTING) {
                            didCpuUpdateState = true;
                            break;
                        }
                    }
                } else {
                    if (cpu.act(game)) {
                        didCpuAct = true;
                        didCpuUpdateState = true;
                        break;
                    }
                }
            }
        }

        if (didCpuAct) {
            notifyStateChanged();
        }

        if (didCpuUpdateState) {
            int delayInMs = (int) (CPU_ACTION_DELAY_IN_SEC * 1000);
            int timerSchedulingAttempts = 0;
            while (timerSchedulingAttempts < MAX_TIMER_SCHEDULING_ATTEMPTS) {
                try {
                    cpuTickTimer.schedule(new UpdateUsersTask(), delayInMs);
                    break;
                } catch (IllegalStateException e) {
                    cpuTickTimer.cancel();
                    cpuTickTimer = new Timer("lobby-cpu-tick", true);
                    timerSchedulingAttempts++;
                }
            }
            if (timerSchedulingAttempts == MAX_TIMER_SCHEDULING_ATTEMPTS) {
                logger.error("Failed to schedule timer for CPU ticks.");
            }
        }
    }

    private void cleanupAfterGameFinished() {
        for (CpuPlayer cpu : cpuPlayers) {
            usernameToIcon.remove(cpu.myName);
        }
        game = null;
        cpuPlayers.clear();
        usersInGame.clear();
        unseenRolePlayers.clear();
        lockTable();
    }

    private class UpdateUsersTask extends TimerTask {
        @Override
        public void run() {
            updateAllUsers();
            notifyStateChanged();
        }
    }

    /**
     * Sends the current lobby or game state to a specific remote user.
     */
    synchronized public void updateUser(WsContext ctx, String userName) {
        if (ctx == null || userName == null) {
            return;
        }
        JSONObject message;
        if (isInGame() && game.hasPlayer(userName)) {
            message = GameToJSONConverter.convert(game, userName, DICTATOR_NAME);
            message.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_GAME_STATE);
            message.put("isTableView", false);
            message.put("dictatorName", DICTATOR_NAME);
        } else {
            message = new JSONObject();
            message.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_LOBBY);
            message.put("usernames", new JSONArray(activeUsernames));
            message.put("isTableView", false);
            message.put("gameMode", getGameMode().toString());
            message.put("dictatorName", DICTATOR_NAME);
        }

        message.put("icon", new JSONObject(usernameToIcon));
        message.put("localPlayers", new JSONArray(localPlayers));
        message.put("disconnectedPlayers", new JSONArray(getDisconnectedPlayers()));
        message.put("expiresAt", timeout);
        String sessionToken = playerSessionTokens.get(userName);
        if (sessionToken != null) {
            message.put("sessionToken", sessionToken);
        }

        safeSend(ctx, message.toString());
    }

    /**
     * Sends the sanitized public lobby or game state to the Center-of-Table connection.
     */
    synchronized public void updateTable() {
        if (tableConnection == null) {
            return;
        }
        JSONObject message;
        if (isInGame()) {
            message = GameToJSONConverter.convertPublicTable(this);
            message.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_GAME_STATE);
        } else {
            message = new JSONObject();
            message.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_LOBBY);
            message.put("usernames", new JSONArray(activeUsernames));
            message.put("icon", new JSONObject(usernameToIcon));
            message.put("isTableView", true);
            message.put("gameMode", getGameMode().toString());
            message.put("dictatorName", DICTATOR_NAME);
            message.put("localPlayers", new JSONArray(localPlayers));
            message.put("disconnectedPlayers", new JSONArray(getDisconnectedPlayers()));
            message.put("expiresAt", timeout);
        }
        safeSend(tableConnection, message.toString());
    }

    private void safeSend(WsContext ctx, String payload) {
        try {
            if (ctx != null && ctx.session != null && ctx.session.isOpen()) {
                ctx.send(payload);
            }
        } catch (Exception e) {
            logger.debug("Skipping websocket send on closed/broken session: {}", e.getMessage());
        }
    }

    // ==================== Game Management ====================

    synchronized public boolean isInGame() {
        return game != null;
    }

    /**
     * Starts a new SecretHitlerGame with all local and remote players in this lobby,
     * filling up to 5 seats with Latin American bots if needed and using Hitler as dictator.
     */
    synchronized public void startNewGame() {
        if (isInGame()) {
            throw new IllegalStateException("Ya hay una partida en curso.");
        }
        if (activeUsernames.isEmpty()) {
            throw new IllegalStateException("Se necesita al menos 1 jugador para iniciar la partida.");
        }
        if (activeUsernames.size() > SecretHitlerGame.MAX_PLAYERS) {
            throw new IllegalStateException("Demasiados jugadores para iniciar la partida.");
        }

        // Ensure every human player has a valid non-default portrait.
        for (String username : activeUsernames) {
            String currentIcon = usernameToIcon.get(username);
            if (currentIcon == null || DEFAULT_ICON.equals(currentIcon) || !isValidPortrait(currentIcon)) {
                String assigned = findFirstFreePortrait();
                usernameToIcon.put(username, assigned);
                usernameToPreferredIcon.put(username, assigned);
            }
        }

        usersInGame.clear();
        usersInGame.addAll(activeUsernames);

        // Fill remaining spots up to MIN_PLAYERS (5) with Latin American historical bots
        List<String> cpuNames = new ArrayList<>();
        cpuPlayers.clear();
        if (usersInGame.size() < SecretHitlerGame.MIN_PLAYERS) {
            int numCpuPlayersToGenerate = SecretHitlerGame.MIN_PLAYERS - usersInGame.size();
            int i = 0;
            while (numCpuPlayersToGenerate > 0) {
                String botName = i < LATIN_BOT_NAMES.length ? LATIN_BOT_NAMES[i] : ("Bot " + (i + 1));
                if (!usersInGame.contains(botName) && !cpuNames.contains(botName)) {
                    cpuNames.add(botName);
                    cpuPlayers.add(new CpuPlayer(botName));
                    usernameToIcon.put(botName, findFirstFreePortrait());
                    numCpuPlayersToGenerate--;
                }
                i++;
            }
        }

        // Dictator is always Hitler
        this.dictatorName = DICTATOR_NAME;

        // Initialize the new game with shuffled player order and selected GameMode
        List<String> playerNames = new ArrayList<>(activeUsernames);
        playerNames.addAll(cpuNames);
        Collections.shuffle(playerNames, SECURE_RANDOM);

        game = new SecretHitlerGame(playerNames, getGameMode());

        for (CpuPlayer cpu : cpuPlayers) {
            cpu.initialize(game);
        }

        // Every local player must privately reveal & acknowledge their secret role
        unseenRolePlayers.clear();
        unseenRolePlayers.addAll(localPlayers);
        lockTable();
        resetTimeout();
    }

    /**
     * Returns the current game.
     */
    synchronized public SecretHitlerGame game() {
        if (game == null) {
            throw new IllegalStateException("No active game in this lobby.");
        }
        return game;
    }

    // ==================== Crypto Helpers ====================

    private static String generateRandomHexToken(int numBytes) {
        byte[] bytes = new byte[numBytes];
        SECURE_RANDOM.nextBytes(bytes);
        return bytesToHex(bytes);
    }

    private static String hashPin(String salt, String pin) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((salt + ":" + pin).getBytes(StandardCharsets.UTF_8));
            return bytesToHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable.", e);
        }
    }

    private static String bytesToHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >>> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
