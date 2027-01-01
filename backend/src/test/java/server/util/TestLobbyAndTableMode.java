package server.util;

import game.CpuPlayer;
import game.GameState;
import game.SecretHitlerGame;
import game.datastructures.Identity;
import game.datastructures.Player;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static org.junit.Assert.*;

public class TestLobbyAndTableMode {

    private Path tempDir;

    @Before
    public void setUp() throws Exception {
        tempDir = Files.createTempDirectory("lobby-store-test-");
    }

    @After
    public void tearDown() throws Exception {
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

    @Test
    public void testPinValidationHashingUnlockAndRateLimiting() {
        Lobby lobby = new Lobby();
        lobby.addLocalPlayer("Ana", "1234", "p3");
        lobby.addLocalPlayer("Luis", "1234", null);

        assertEquals(Arrays.asList("Ana", "Luis"), lobby.getLocalPlayers());
        assertEquals("p3", lobby.getUsernameToIconMap().get("Ana"));
        String luisIcon = lobby.getUsernameToIconMap().get("Luis");
        assertNotNull(luisIcon);
        assertTrue(Lobby.isValidPortrait(luisIcon));
        assertNotEquals("p3", luisIcon);

        // Invalid local player inputs
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("Ana", "5678", null));
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("   ", "5678", null));
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("NombreMuyLargo13", "5678", null));
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("Eva", "123", null));
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("Eva", "12345", null));
        assertThrowsException(IllegalArgumentException.class, () -> lobby.addLocalPlayer("Eva", "12ab", null));

        // Local icon conflict vs valid update
        assertFalse(lobby.trySetLocalPlayerIcon("Luis", "p3"));
        assertTrue(lobby.trySetLocalPlayerIcon("Luis", "p7"));
        assertEquals("p7", lobby.getUsernameToIconMap().get("Luis"));

        // Rate limit Ana after 5 failed attempts within 30s
        for (int i = 0; i < 5; i++) {
            assertNull(lobby.unlockLocalPlayer("Ana", "0000"));
        }
        assertTrue(lobby.isPinRateLimited("Ana"));
        // Even correct PIN must be rejected while rate-limited
        assertNull(lobby.unlockLocalPlayer("Ana", "1234"));

        // Luis is independent and can still unlock with his PIN
        assertFalse(lobby.isPinRateLimited("Luis"));
        String token = lobby.unlockLocalPlayer("Luis", "1234");
        assertNotNull(token);
        assertTrue(lobby.validateUnlockToken("Luis", token));
        assertFalse(lobby.validateUnlockToken("Ana", token));
        assertFalse(lobby.validateUnlockToken("Luis", "wrong-token"));

        // Locking clears unlock token immediately
        lobby.lockTable();
        assertFalse(lobby.validateUnlockToken("Luis", token));
        assertNull(lobby.getActiveUnlockedPlayer());
    }

    @Test
    public void testRandomDictatorBotPortraitsAndPendingActions() {
        Lobby lobby = new Lobby();
        lobby.addLocalPlayer("Ana", "1111", "p1");
        lobby.addLocalPlayer("Luis", "2222", "p2");

        lobby.startNewGame();

        // Dictator name must ALWAYS be Hitler
        assertEquals("Hitler", lobby.getDictatorName());
        assertEquals(1, Lobby.DICTATOR_NAMES.length);
        assertEquals("Hitler", Lobby.DICTATOR_NAMES[0]);

        // Filled up to 5 with Latin American bots, all having distinct valid portraits
        assertEquals(5, lobby.game().getPlayerList().size());
        Map<String, String> icons = lobby.getUsernameToIconMap();
        Set<String> usedPortraits = new HashSet<>();
        for (Player p : lobby.game().getPlayerList()) {
            String icon = icons.get(p.getUsername());
            assertNotNull("Missing portrait for " + p.getUsername(), icon);
            assertTrue("Invalid portrait " + icon, Lobby.isValidPortrait(icon));
            assertTrue("Duplicate portrait " + icon, usedPortraits.add(icon));
        }

        // Initial unseenRolePlayers & pendingLocalActions
        assertEquals(Arrays.asList("Ana", "Luis"), lobby.getUnseenRolePlayers());
        Map<String, String> pending = lobby.getPendingLocalActions();
        assertEquals("ROLE_REVEAL", pending.get("Ana"));
        assertEquals("ROLE_REVEAL", pending.get("Luis"));

        lobby.ackRoleReveal("Ana");
        assertFalse(lobby.needsRoleReveal("Ana"));
        assertTrue(lobby.needsRoleReveal("Luis"));
        assertEquals("ROLE_REVEAL", lobby.getPendingLocalActions().get("Luis"));
    }

    @Test
    public void testPublicVsPrivateJsonSanitizationAcrossGameLifecycle() {
        Lobby lobby = new Lobby();
        String[] names = {"Ana", "Luis", "Eva", "Carlos", "Sofía"};
        for (int i = 0; i < names.length; i++) {
            lobby.addLocalPlayer(names[i], String.format("%04d", 1000 + i), "p" + (i + 1));
        }
        lobby.startNewGame();
        for (String name : names) {
            lobby.ackRoleReveal(name);
        }

        // 1. Nomination phase: public view MUST NOT contain any role IDs or hands
        JSONObject publicNom = GameToJSONConverter.convertPublicTable(lobby);
        assertTrue(publicNom.getBoolean("isTableView"));
        assertEquals("Hitler", publicNom.getString("dictatorName"));
        assertEquals("CLASSIC", publicNom.getString("gameMode"));
        assertFalse(publicNom.has("presidentChoices"));
        assertFalse(publicNom.has("presidentChoiceCards"));
        assertFalse(publicNom.has("chancellorChoices"));
        assertFalse(publicNom.has("chancellorChoiceCards"));
        assertFalse(publicNom.has("peek"));
        assertFalse(publicNom.has("peekCards"));
        assertFalse(publicNom.has("auditCards"));
        JSONObject pubPlayers = publicNom.getJSONObject("players");
        for (String name : names) {
            JSONObject pObj = pubPlayers.getJSONObject(name);
            assertTrue(pObj.has("alive"));
            assertTrue(pObj.has("investigated"));
            assertFalse("Public table MUST NOT leak role id for " + name, pObj.has("id"));
        }

        String president = lobby.game().getCurrentPresident();
        assertEquals("NOMINATE", lobby.getPendingLocalActions().get(president));

        // Pick another player to nominate
        String nominee = Arrays.stream(names).filter(n -> !n.equals(president)).findFirst().orElseThrow();
        lobby.game().nominateChancellor(nominee);

        // 2. Voting phase: all 5 living local players have pending "VOTE"
        Map<String, String> votingPending = lobby.getPendingLocalActions();
        assertEquals(5, votingPending.size());
        for (String name : names) {
            assertEquals("VOTE", votingPending.get(name));
        }

        // First player votes NO; public table must mask active vote boolean while keeping key
        lobby.game().registerVote(names[0], false);
        assertFalse(lobby.getPendingLocalActions().containsKey(names[0]));
        JSONObject pubVoting = GameToJSONConverter.convertPublicTable(lobby);
        JSONObject maskedVotes = pubVoting.getJSONObject("userVotes");
        assertTrue(maskedVotes.has(names[0]));
        assertTrue("Active table vote should be masked during voting", maskedVotes.getBoolean(names[0]));

        // Remaining 4 vote YES -> government passes -> LEGISLATIVE_PRESIDENT
        for (int i = 1; i < names.length; i++) {
            lobby.game().registerVote(names[i], true);
        }
        assertEquals(GameState.LEGISLATIVE_PRESIDENT, lobby.game().getState());

        // Public table MUST NOT leak presidentChoices; private view for president MUST include them
        JSONObject pubPres = GameToJSONConverter.convertPublicTable(lobby);
        assertFalse(pubPres.has("presidentChoices"));
        assertFalse(pubPres.has("chancellorChoices"));
        assertEquals("PRESIDENT_CARDS", pubPres.getJSONObject("pendingLocalActions").getString(president));

        String presPin = String.format("%04d", 1000 + Arrays.asList(names).indexOf(president));
        String presToken = lobby.unlockLocalPlayer(president, presPin);
        assertNotNull(presToken);
        JSONObject privPres = GameToJSONConverter.convertPrivateView(lobby, president, presToken);
        assertEquals("private-view", privPres.getString("type"));
        assertEquals(president, privPres.getString("target"));
        assertEquals(presToken, privPres.getString("unlockToken"));
        assertEquals("PRESIDENT_CARDS", privPres.getString("pendingAction"));
        assertFalse(privPres.getBoolean("needsRoleReveal"));
        JSONObject privGameState = privPres.getJSONObject("gameState");
        assertTrue(privGameState.has("presidentChoices"));
        assertEquals(3, privGameState.getJSONArray("presidentChoices").length());
        assertEquals(lobby.game().getPlayer(president).getIdentity().toString(),
                privGameState.getJSONObject("players").getJSONObject(president).getString("id"));

        // President discards -> LEGISLATIVE_CHANCELLOR
        lobby.game().presidentDiscardPolicy(0);
        lobby.lockTable();
        assertEquals(GameState.LEGISLATIVE_CHANCELLOR, lobby.game().getState());

        JSONObject pubChan = GameToJSONConverter.convertPublicTable(lobby);
        assertFalse(pubChan.has("chancellorChoices"));
        assertEquals("CHANCELLOR_CARDS", pubChan.getJSONObject("pendingLocalActions").getString(nominee));

        String chanPin = String.format("%04d", 1000 + Arrays.asList(names).indexOf(nominee));
        String chanToken = lobby.unlockLocalPlayer(nominee, chanPin);
        JSONObject privChan = GameToJSONConverter.convertPrivateView(lobby, nominee, chanToken);
        assertEquals("CHANCELLOR_CARDS", privChan.getString("pendingAction"));
        assertEquals(2, privChan.getJSONObject("gameState").getJSONArray("chancellorChoices").length());

        // Play out rounds until game finishes to confirm public table reveals roles ONLY on victory
        SecretHitlerGame game = lobby.game();
        int safety = 200;
        while (!game.hasGameFinished() && safety-- > 0) {
            switch (game.getState()) {
                case CHANCELLOR_NOMINATION:
                    for (Player p : game.getPlayerList()) {
                        String candidate = p.getUsername();
                        if (p.isAlive()
                                && !candidate.equals(game.getCurrentPresident())
                                && !candidate.equals(game.getLastChancellor())
                                && !(game.getLivingPlayerCount() > 5 && candidate.equals(game.getLastPresident()))) {
                            game.nominateChancellor(candidate);
                            break;
                        }
                    }
                    break;
                case CHANCELLOR_VOTING:
                    for (Player p : game.getPlayerList()) {
                        if (p.isAlive() && !game.hasPlayerVoted(p.getUsername())) {
                            game.registerVote(p.getUsername(), true);
                        }
                    }
                    break;
                case LEGISLATIVE_PRESIDENT:
                    game.presidentDiscardPolicy(0);
                    break;
                case LEGISLATIVE_CHANCELLOR:
                    game.chancellorEnactPolicy(0);
                    break;
                case PRESIDENTIAL_POWER_PEEK:
                    game.endPeek();
                    break;
                case PRESIDENTIAL_POWER_INVESTIGATE:
                    for (Player p : game.getPlayerList()) {
                        if (p.isAlive() && !p.hasBeenInvestigated() && !p.getUsername().equals(game.getCurrentPresident())) {
                            game.investigatePlayer(p.getUsername());
                            break;
                        }
                    }
                    break;
                case PRESIDENTIAL_POWER_EXECUTION:
                    for (Player p : game.getPlayerList()) {
                        if (p.isAlive() && !p.getUsername().equals(game.getCurrentPresident())) {
                            game.executePlayer(p.getUsername());
                            break;
                        }
                    }
                    break;
                case PRESIDENTIAL_POWER_ELECTION:
                    for (Player p : game.getPlayerList()) {
                        if (p.isAlive() && !p.getUsername().equals(game.getCurrentPresident())) {
                            game.electNextPresident(p.getUsername());
                            break;
                        }
                    }
                    break;
                case POST_LEGISLATIVE:
                    game.endPresidentialTerm();
                    break;
                default:
                    break;
            }
        }
        assertTrue("Expected game to finish within 200 steps", game.hasGameFinished());

        JSONObject pubFinal = GameToJSONConverter.convertPublicTable(lobby);
        JSONObject finalPlayers = pubFinal.getJSONObject("players");
        for (String name : names) {
            assertTrue("Roles must be revealed on victory for " + name,
                    finalPlayers.getJSONObject(name).has("id"));
        }
        assertEquals(0, pubFinal.getJSONObject("pendingLocalActions").length());
    }

    @Test
    public void testFifteenMinuteTtlAndExpiration() {
        assertEquals(15L, Lobby.LOBBY_TIMEOUT_DURATION_IN_MIN);
        Lobby lobby = new Lobby();
        long remainingMs = lobby.getTimeout() - System.currentTimeMillis();
        assertTrue("Expected ~15 min TTL, got " + remainingMs + "ms",
                remainingMs >= 14 * 60_000L && remainingMs <= 15 * 60_000L + 5_000L);
        assertFalse(lobby.hasTimedOut());

        lobby.setTimeout(System.currentTimeMillis() - 1000L);
        assertTrue(lobby.hasTimedOut());

        lobby.resetTimeout();
        assertFalse(lobby.hasTimedOut());
    }

    @Test
    public void testSerializationRoundtripLobbyStoreAndCpuRandomReinit() throws Exception {
        LobbyStore store = new LobbyStore("", "dictador-secreto-db", tempDir);
        Lobby lobby = new Lobby();
        lobby.addLocalPlayer("Ana", "4321", "p4");
        lobby.startNewGame();
        lobby.ackRoleReveal("Ana");

        store.saveSync("WXYZ", lobby);

        Lobby restored = store.load("WXYZ");
        assertNotNull(restored);
        assertEquals(lobby.getTableSessionToken(), restored.getTableSessionToken());
        assertEquals(lobby.getDictatorName(), restored.getDictatorName());
        assertEquals(Arrays.asList("Ana"), restored.getLocalPlayers());
        assertTrue(restored.isInGame());
        assertEquals(4, restored.getCpuPlayers().size());

        // Salted PIN hash survives roundtrip
        assertNull(restored.unlockLocalPlayer("Ana", "0000"));
        String unlockToken = restored.unlockLocalPlayer("Ana", "4321");
        assertNotNull(unlockToken);
        assertTrue(restored.validateUnlockToken("Ana", unlockToken));

        // Deserialized CpuPlayers must NOT throw NPE on random when acting
        SecretHitlerGame restoredGame = restored.game();
        if ("Ana".equals(restoredGame.getCurrentPresident())) {
            String botTarget = restored.getCpuPlayers().iterator().next().myName;
            restoredGame.nominateChancellor(botTarget);
        }
        // Let deserialized CPUs nominate and/or vote (both exercise CpuPlayer.random)
        for (CpuPlayer cpu : restored.getCpuPlayers()) {
            cpu.update(restoredGame);
            cpu.act(restoredGame);
        }
        if (restoredGame.getState() == GameState.CHANCELLOR_VOTING) {
            for (CpuPlayer cpu : restored.getCpuPlayers()) {
                cpu.act(restoredGame);
            }
            assertTrue("Expected CPUs to cast votes without NPE", restoredGame.getVotes().size() >= 1);
        }

        // Expired lobbies must be ignored by LobbyStore.load / loadAll
        Lobby expired = new Lobby();
        expired.addLocalPlayer("Viejo", "9999", "p1");
        String base64 = LobbyStore.serializeLobby(expired);
        JSONObject expiredDoc = new JSONObject();
        expiredDoc.put("payload", base64);
        expiredDoc.put("expiresAt", System.currentTimeMillis() - 5000L);
        expiredDoc.put("updatedAt", System.currentTimeMillis() - 10_000L);
        Files.writeString(tempDir.resolve("EXPD.json"), expiredDoc.toString());

        assertNull("Expired lobby must not load", store.load("EXPD"));
        Map<String, Lobby> all = store.loadAll();
        assertTrue(all.containsKey("WXYZ"));
        assertFalse(all.containsKey("EXPD"));
        store.shutdown();
    }

    @Test
    public void testRemoveLocalAndKickPlayerBeforeGame() {
        Lobby lobby = new Lobby();
        lobby.addLocalPlayer("Ana", "1234", "p1");
        lobby.addLocalPlayer("Luis", "5678", "p2");

        assertTrue(lobby.removeLocalPlayer("Luis"));
        assertFalse(lobby.isLocalPlayer("Luis"));
        assertFalse(lobby.hasUserWithName("Luis"));
        assertEquals(1, lobby.getUserCount());

        lobby.kickPlayer("Ana");
        assertEquals(0, lobby.getUserCount());
        assertThrowsException(IllegalStateException.class, lobby::startNewGame);
    }

    private static void assertThrowsException(Class<? extends Throwable> expected, Runnable action) {
        try {
            action.run();
        } catch (Throwable t) {
            if (expected.isInstance(t)) {
                return;
            }
            fail("Expected " + expected.getName() + " but caught " + t.getClass().getName() + ": " + t.getMessage());
        }
        fail("Expected " + expected.getName() + " but nothing was thrown.");
    }
}
