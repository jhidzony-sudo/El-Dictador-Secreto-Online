package game;

import game.datastructures.Deck;
import game.datastructures.Identity;
import game.datastructures.Player;
import game.datastructures.Policy;
import game.datastructures.PolicyCatalog;
import game.datastructures.board.EpicBoard;
import game.datastructures.board.PresidentialPower;
import org.json.JSONObject;
import org.junit.Test;
import server.util.GameToJSONConverter;
import server.util.Lobby;
import server.util.LobbyStore;

import java.util.*;

import static org.junit.Assert.*;

public class TestEpicModeAndMoralLaws {

    private List<String> makePlayers(int count) {
        List<String> list = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            list.add("P" + i);
        }
        return list;
    }

    private String findPlayerWithRole(SecretHitlerGame game, Identity role) {
        for (Player p : game.getPlayerList()) {
            if (p.getIdentity() == role) {
                return p.getUsername();
            }
        }
        return null;
    }

    private void passVoteUnanimously(SecretHitlerGame game) {
        for (Player p : game.getPlayerList()) {
            if (p.isAlive()) {
                game.registerVote(p.getUsername(), true);
            }
        }
    }

    private void failVoteUnanimously(SecretHitlerGame game) {
        for (Player p : game.getPlayerList()) {
            if (p.isAlive()) {
                game.registerVote(p.getUsername(), false);
            }
        }
    }

    private void seedDrawTop(SecretHitlerGame game, Policy... topFirst) {
        Deck draw = game.getDrawDeckForTest();
        for (int i = topFirst.length - 1; i >= 0; i--) {
            draw.add(topFirst[i]);
        }
    }

    private void playGovernmentEnacting(SecretHitlerGame game, Policy.Type desiredType) {
        // Pick an eligible non-Hitler chancellor if fascists can win by election
        String nominee = null;
        for (String candidate : game.getEligibleChancellors()) {
            if (!game.getPlayer(candidate).isHitler()) {
                nominee = candidate;
                break;
            }
        }
        if (nominee == null) {
            nominee = game.getEligibleChancellors().get(0);
        }
        game.nominateChancellor(nominee);
        passVoteUnanimously(game);

        // Seed 3-4 cards of the desired type on top before voting? Better: seed BEFORE legislative session
        // Here we already drew cards, so instead enact if present; callers use seedDrawTop beforehand.
        while (game.getState() == GameState.LEGISLATIVE_PRESIDENT) {
            List<Policy> hand = game.getPresidentLegislativeChoices();
            int discardIdx = 0;
            for (int i = 0; i < hand.size(); i++) {
                if (hand.get(i).getType() != desiredType) {
                    discardIdx = i;
                    break;
                }
            }
            game.presidentDiscardPolicy(discardIdx);
        }
        List<Policy> chanHand = game.getChancellorLegislativeChoices();
        int enactIdx = 0;
        for (int i = 0; i < chanHand.size(); i++) {
            if (chanHand.get(i).getType() == desiredType) {
                enactIdx = i;
                break;
            }
        }
        game.chancellorEnactPolicy(enactIdx);
    }

    private void seedAndEnact(SecretHitlerGame game, Policy.Type type) {
        List<Policy> pool = type == Policy.Type.LIBERAL
                ? PolicyCatalog.getAllLiberalPolicies()
                : PolicyCatalog.getAllFascistPolicies();
        int n = game.getActiveCrisis() == CrisisType.EMERGENCY_DRAW ? 4 : 3;
        Policy[] cards = new Policy[n];
        for (int i = 0; i < n; i++) {
            cards[i] = pool.get(i % pool.size());
        }
        seedDrawTop(game, cards);
        playGovernmentEnacting(game, type);
    }

    @Test
    public void testPolicyCatalogAndDeckSizes() {
        List<Policy> libs = PolicyCatalog.getAllLiberalPolicies();
        List<Policy> fasc = PolicyCatalog.getAllFascistPolicies();
        assertEquals(10, libs.size());
        assertEquals(16, fasc.size());

        Set<String> ids = new HashSet<>();
        Set<String> titles = new HashSet<>();
        for (Policy p : libs) {
            assertEquals(Policy.Type.LIBERAL, p.getType());
            assertTrue(ids.add(p.getId()));
            assertTrue(titles.add(p.getTitle()));
            assertFalse(p.getDescription().isBlank());
        }
        for (Policy p : fasc) {
            assertEquals(Policy.Type.FASCIST, p.getType());
            assertTrue(ids.add(p.getId()));
            assertTrue(titles.add(p.getTitle()));
            assertFalse(p.getDescription().isBlank());
        }

        // Backward-compatible 1-arg Policy constructor
        Policy legacyLib = new Policy(Policy.Type.LIBERAL);
        assertEquals(Policy.Type.LIBERAL, legacyLib.getType());
        assertNotNull(legacyLib.getId());
        assertNotNull(legacyLib.getTitle());
        assertNotNull(legacyLib.getDescription());

        // CLASSIC deck = 17 (6 Blue + 11 Red) with distinct titles
        SecretHitlerGame classic = new SecretHitlerGame(makePlayers(5), GameMode.CLASSIC);
        assertEquals(17, classic.getDrawSize());
        assertEquals(5, classic.getLiberalPoliciesToWin());
        assertEquals(6, classic.getFascistPoliciesToWin());
        assertEquals(3, classic.getMinPoliciesForChancellorVictory());
        assertEquals(5, classic.getVetoUnlockThreshold());

        // EPIC deck = 24 (9 Blue + 15 Red) with distinct IDs
        SecretHitlerGame epic = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        assertEquals(24, epic.getDrawSize());
        assertEquals(7, epic.getLiberalPoliciesToWin());
        assertEquals(8, epic.getFascistPoliciesToWin());
        assertEquals(5, epic.getMinPoliciesForChancellorVictory());
        assertEquals(6, epic.getVetoUnlockThreshold());

        Deck epicDeck = epic.getDrawDeckForTest();
        int blueCount = 0;
        int redCount = 0;
        Set<String> deckIds = new HashSet<>();
        for (int i = 0; i < epicDeck.getSize(); i++) {
            Policy p = epicDeck.peek(i);
            assertTrue("Epic deck cards should be distinct", deckIds.add(p.getId()));
            if (p.getType() == Policy.Type.LIBERAL) {
                blueCount++;
            } else {
                redCount++;
            }
        }
        assertEquals(9, blueCount);
        assertEquals(15, redCount);
    }

    @Test
    public void testEpicBoardPowersAndVictoryThresholds() {
        EpicBoard board = new EpicBoard();
        assertEquals(7, board.getLiberalPoliciesToWin());
        assertEquals(8, board.getFascistPoliciesToWin());
        assertEquals(5, board.getMinPoliciesForChancellorVictory());
        assertEquals(6, board.getVetoUnlockThreshold());
        assertNull(board.getLastEnactedPolicyCard());
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());

        List<Policy> reds = PolicyCatalog.getAllFascistPolicies();
        List<Policy> blues = PolicyCatalog.getAllLiberalPolicies();

        // Enact Red 1..7 and verify exact powers and thresholds
        board.enactPolicy(reds.get(0)); // 1
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());
        assertFalse(board.fascistsCanWinByElection());

        board.enactPolicy(reds.get(1)); // 2
        assertEquals(PresidentialPower.INVESTIGATE, board.getActivatedPower());

        board.enactPolicy(reds.get(2)); // 3
        assertEquals(PresidentialPower.PEEK, board.getActivatedPower());

        board.enactPolicy(reds.get(3)); // 4
        assertEquals(PresidentialPower.ELECTION, board.getActivatedPower());
        assertFalse(board.fascistsCanWinByElection());

        board.enactPolicy(reds.get(4)); // 5
        assertEquals(PresidentialPower.BAN_CHANCELLOR, board.getActivatedPower());
        assertTrue(board.fascistsCanWinByElection());
        assertFalse(board.isVetoUnlocked());

        board.enactPolicy(reds.get(5)); // 6
        assertEquals(PresidentialPower.EXECUTION, board.getActivatedPower());
        assertTrue(board.isVetoUnlocked());
        assertFalse(board.isFascistVictory());

        board.enactPolicy(reds.get(6)); // 7
        assertEquals(PresidentialPower.EXECUTION, board.getActivatedPower());
        assertTrue(board.isVetoUnlocked());
        assertFalse(board.isFascistVictory());

        // Enact Blue 1..6 and check Blue powers (3=BLUE_AUDIT, 5=BLUE_IMMUNITY)
        board.enactPolicy(blues.get(0)); // 1
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());
        board.enactPolicy(blues.get(1)); // 2
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());
        board.enactPolicy(blues.get(2)); // 3
        assertEquals(PresidentialPower.BLUE_AUDIT, board.getActivatedPower());
        board.enactPolicy(blues.get(3)); // 4
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());
        board.enactPolicy(blues.get(4)); // 5
        assertEquals(PresidentialPower.BLUE_IMMUNITY, board.getActivatedPower());
        assertFalse(board.isLiberalVictory());
        board.enactPolicy(blues.get(5)); // 6
        assertEquals(PresidentialPower.NONE, board.getActivatedPower());
        assertFalse(board.isLiberalVictory());

        assertEquals(6, board.getEnactedLiberalPolicies().size());
        assertEquals(7, board.getEnactedFascistPolicies().size());
        assertEquals(blues.get(5).getId(), board.getLastEnactedPolicyCard().getId());

        // 7th Blue wins Liberal
        board.enactPolicy(blues.get(6));
        assertTrue(board.isLiberalVictory());

        // Separate board: 8th Red wins Fascist
        EpicBoard redWinBoard = new EpicBoard();
        for (int i = 0; i < 7; i++) {
            redWinBoard.enactPolicy(reds.get(i));
            assertFalse(redWinBoard.isFascistVictory());
        }
        redWinBoard.enactPolicy(reds.get(7));
        assertTrue(redWinBoard.isFascistVictory());
    }

    @Test
    public void testHitlerIsBlindInEpicModeForAllPlayerCounts() {
        for (int count : new int[]{5, 6, 7, 10}) {
            SecretHitlerGame classic = new SecretHitlerGame(makePlayers(count), GameMode.CLASSIC);
            assertEquals(count <= 6, classic.doesHitlerKnowFascists());

            SecretHitlerGame epic = new SecretHitlerGame(makePlayers(count), GameMode.EPIC);
            assertFalse("Hitler must be blind in EPIC for " + count + " players", epic.doesHitlerKnowFascists());

            String hitler = findPlayerWithRole(epic, Identity.HITLER);
            String fascist = findPlayerWithRole(epic, Identity.FASCIST);
            assertNotNull(hitler);
            assertNotNull(fascist);

            JSONObject hitlerJson = GameToJSONConverter.convert(epic, hitler);
            assertFalse(hitlerJson.getBoolean("hitlerKnowsFascists"));
            assertTrue(hitlerJson.getJSONObject("players").getJSONObject(hitler).has("id"));
            assertFalse("Hitler must NOT see fascist role in EPIC JSON",
                    hitlerJson.getJSONObject("players").getJSONObject(fascist).has("id"));

            // Fascist still knows Hitler in EPIC
            JSONObject fascistJson = GameToJSONConverter.convert(epic, fascist);
            assertEquals("HITLER", fascistJson.getJSONObject("players").getJSONObject(hitler).getString("id"));

            // CpuPlayer for Hitler in EPIC must only know self
            CpuPlayer hitlerCpu = new CpuPlayer(hitler);
            hitlerCpu.initialize(epic);
            assertEquals(1, hitlerCpu.knownPlayerRoles.size());
            assertEquals(Identity.HITLER, hitlerCpu.knownPlayerRoles.get(hitler));
            assertFalse(hitlerCpu.knownPlayerRoles.containsKey(fascist));
        }
    }

    @Test
    public void testBanChancellorPowerAndFallback() {
        SecretHitlerGame game = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        // Pre-enact 4 Red policies on board so the next Red enactment is #5 -> BAN_CHANCELLOR
        List<Policy> reds = PolicyCatalog.getAllFascistPolicies();
        for (int i = 0; i < 4; i++) {
            game.getBoardForTest().enactPolicy(reds.get(i));
        }

        seedAndEnact(game, Policy.Type.FASCIST);
        assertEquals(5, game.getNumFascistPolicies());
        assertEquals(GameState.INFILTRATOR_OATH, game.getState());
        game.swearInfiltratorOath(game.getInfiltratorPlayer().getUsername(), Identity.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_BAN_CHANCELLOR, game.getState());

        // Pick a living non-president player to ban (also avoid picking who will be next president)
        String currentPres = game.getCurrentPresident();
        List<Player> players = game.getPlayerList();
        int presIdx = Integer.parseInt(currentPres.substring(1));
        String nextPres = "P" + ((presIdx + 1) % 5);
        String bannedTarget = "P" + ((presIdx + 2) % 5);

        game.banChancellor(bannedTarget);
        assertEquals(bannedTarget, game.getPendingBannedChancellor());
        assertNull(game.getActiveBannedChancellor());
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());

        game.endPresidentialTerm();
        assertEquals(nextPres, game.getCurrentPresident());
        assertEquals(bannedTarget, game.getActiveBannedChancellor());
        assertNull(game.getPendingBannedChancellor());
        assertFalse(game.isEligibleChancellor(bannedTarget));

        try {
            game.nominateChancellor(bannedTarget);
            fail("Expected banned chancellor nomination to be rejected.");
        } catch (IllegalArgumentException expected) {
            // expected
        }

        // Nominate another eligible player, fail vote, end term -> ban clears after 1 full round
        String otherEligible = game.getEligibleChancellors().get(0);
        assertNotEquals(bannedTarget, otherEligible);
        game.nominateChancellor(otherEligible);
        failVoteUnanimously(game);
        game.endPresidentialTerm();
        assertNull("Ban must expire after 1 full round", game.getActiveBannedChancellor());

        // Test deadlock fallback: 3 living players -> P1 (currentPresident), P2 (lastChancellor), P3 (activeBannedChancellor)
        SecretHitlerGame fb = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        for (int i = 0; i < 4; i++) {
            fb.getBoardForTest().enactPolicy(reds.get(i));
        }
        seedDrawTop(fb, reds.get(4), reds.get(5), reds.get(6));
        fb.nominateChancellor("P2"); // lastChancellor = P2
        passVoteUnanimously(fb);
        fb.presidentDiscardPolicy(0);
        fb.chancellorEnactPolicy(0);
        assertEquals(GameState.INFILTRATOR_OATH, fb.getState());
        fb.swearInfiltratorOath(fb.getInfiltratorPlayer().getUsername(), Identity.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_BAN_CHANCELLOR, fb.getState());
        fb.banChancellor("P3"); // ban P3
        fb.getPlayer("P0").kill();
        fb.getPlayer("P4").kill();
        fb.endPresidentialTerm();
        // Ensure a randomly triggered midgame TERM_AMNESTY crisis does not make P2 eligible here
        fb.setActiveCrisisForTest(CrisisType.NONE);

        assertEquals("P1", fb.getCurrentPresident());
        assertEquals("P2", fb.getLastChancellor());
        assertEquals("P3", fb.getActiveBannedChancellor());
        assertEquals(3, fb.getLivingPlayerCount());
        assertTrue("Banned player must be allowed when no other eligible candidate exists",
                fb.isEligibleChancellor("P3"));
        fb.nominateChancellor("P3");
        assertEquals(GameState.CHANCELLOR_VOTING, fb.getState());
    }

    @Test
    public void testBlueAuditDiscardZeroOneAndKeepBoth() {
        List<Policy> blues = PolicyCatalog.getAllLiberalPolicies();
        List<Policy> reds = PolicyCatalog.getAllFascistPolicies();

        // Case 0: discard index 0
        SecretHitlerGame g0 = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        g0.getBoardForTest().enactPolicy(blues.get(0));
        g0.getBoardForTest().enactPolicy(blues.get(1));
        Policy c0 = reds.get(0);
        Policy c1 = blues.get(9);
        // Seed top 3 to draw for legislative + c0, c1 underneath
        seedDrawTop(g0, blues.get(2), blues.get(3), blues.get(4), c0, c1);
        playGovernmentEnacting(g0, Policy.Type.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_BLUE_AUDIT, g0.getState());
        List<Policy> audit0 = g0.getBlueAuditCards();
        assertEquals(2, audit0.size());
        assertEquals(c0.getId(), audit0.get(0).getId());
        assertEquals(c1.getId(), audit0.get(1).getId());
        int discardBefore0 = g0.getDiscardSize();
        g0.resolveBlueAudit(0);
        assertEquals(GameState.POST_LEGISLATIVE, g0.getState());
        assertEquals(discardBefore0 + 1, g0.getDiscardSize());
        assertEquals(c1.getId(), g0.getDrawDeckForTest().peek(0).getId());

        // Case 1: discard index 1
        SecretHitlerGame g1 = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        g1.getBoardForTest().enactPolicy(blues.get(0));
        g1.getBoardForTest().enactPolicy(blues.get(1));
        seedDrawTop(g1, blues.get(2), blues.get(3), blues.get(4), c0, c1);
        playGovernmentEnacting(g1, Policy.Type.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_BLUE_AUDIT, g1.getState());
        int discardBefore1 = g1.getDiscardSize();
        g1.resolveBlueAudit(1);
        assertEquals(GameState.POST_LEGISLATIVE, g1.getState());
        assertEquals(discardBefore1 + 1, g1.getDiscardSize());
        assertEquals(c0.getId(), g1.getDrawDeckForTest().peek(0).getId());

        // Case -1: keep both
        SecretHitlerGame gKeep = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        gKeep.getBoardForTest().enactPolicy(blues.get(0));
        gKeep.getBoardForTest().enactPolicy(blues.get(1));
        seedDrawTop(gKeep, blues.get(2), blues.get(3), blues.get(4), c0, c1);
        playGovernmentEnacting(gKeep, Policy.Type.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_BLUE_AUDIT, gKeep.getState());
        int discardBeforeKeep = gKeep.getDiscardSize();
        gKeep.resolveBlueAudit(-1);
        assertEquals(GameState.POST_LEGISLATIVE, gKeep.getState());
        assertEquals(discardBeforeKeep, gKeep.getDiscardSize());
        assertEquals(c0.getId(), gKeep.getDrawDeckForTest().peek(0).getId());
        assertEquals(c1.getId(), gKeep.getDrawDeckForTest().peek(1).getId());
    }

    @Test
    public void testBlueImmunityBlocksExecutionAndConsumesShield() {
        SecretHitlerGame game = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        List<Policy> blues = PolicyCatalog.getAllLiberalPolicies();
        List<Policy> reds = PolicyCatalog.getAllFascistPolicies();
        for (int i = 0; i < 4; i++) {
            game.getBoardForTest().enactPolicy(blues.get(i));
        }

        // Enact 5th Blue -> BLUE_IMMUNITY
        seedAndEnact(game, Policy.Type.LIBERAL);
        assertEquals(5, game.getNumLiberalPolicies());
        assertEquals(GameState.PRESIDENTIAL_POWER_BLUE_IMMUNITY, game.getState());

        // Protect Hitler (verifies any living player, even self if president is Hitler!)
        String hitler = findPlayerWithRole(game, Identity.HITLER);
        game.grantImmunity(hitler);
        assertEquals(hitler, game.getProtectedPlayer());
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());
        game.endPresidentialTerm();

        // Pre-seed 5 Red policies on board so next Red is #6 -> EXECUTION
        for (int i = 0; i < 5; i++) {
            game.getBoardForTest().enactPolicy(reds.get(i));
        }
        game.setActiveCrisisForTest(CrisisType.NONE);
        seedAndEnact(game, Policy.Type.FASCIST);
        assertEquals(6, game.getNumFascistPolicies());
        assertEquals(GameState.INFILTRATOR_OATH, game.getState());
        game.swearInfiltratorOath(game.getInfiltratorPlayer().getUsername(), Identity.LIBERAL);
        assertEquals(GameState.PRESIDENTIAL_POWER_EXECUTION, game.getState());

        // Execute shielded Hitler -> BLOCKED!
        game.executePlayer(hitler);
        assertTrue("Shielded player must survive execution", game.getPlayer(hitler).isAlive());
        assertNull("Shield must be consumed", game.getProtectedPlayer());
        assertTrue("lastExecutionBlocked must be true", game.wasLastExecutionBlocked());
        assertEquals(hitler, game.getTarget());
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());
        assertFalse(game.hasGameFinished());

        // Next round resets lastExecutionBlocked
        game.endPresidentialTerm();
        assertFalse(game.wasLastExecutionBlocked());

        // 7th Red -> EXECUTION again -> now Hitler is unshielded and dies -> LIBERAL_VICTORY_EXECUTION!
        game.setActiveCrisisForTest(CrisisType.NONE);
        seedAndEnact(game, Policy.Type.FASCIST);
        assertEquals(7, game.getNumFascistPolicies());
        assertEquals(GameState.PRESIDENTIAL_POWER_EXECUTION, game.getState());
        game.executePlayer(hitler);
        assertFalse(game.getPlayer(hitler).isAlive());
        assertFalse(game.wasLastExecutionBlocked());
        assertEquals(GameState.LIBERAL_VICTORY_EXECUTION, game.getState());
        assertTrue(game.hasGameFinished());
    }

    @Test
    public void testAllFourEpicCrisesAndTriggers() {
        // 1. EMERGENCY_DRAW: 4 -> 3 -> 2 discard flow
        SecretHitlerGame gEmerg = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        gEmerg.setActiveCrisisForTest(CrisisType.EMERGENCY_DRAW);
        gEmerg.nominateChancellor("P1");
        passVoteUnanimously(gEmerg);
        assertEquals(GameState.LEGISLATIVE_PRESIDENT, gEmerg.getState());
        assertEquals(4, gEmerg.getPresidentLegislativeChoices().size());
        assertEquals(2, gEmerg.getPresidentDiscardsRemaining());

        int discardBefore = gEmerg.getDiscardSize();
        gEmerg.presidentDiscardPolicy(3); // 4 -> 3: stays LEGISLATIVE_PRESIDENT
        assertEquals(GameState.LEGISLATIVE_PRESIDENT, gEmerg.getState());
        assertEquals(3, gEmerg.getPresidentLegislativeChoices().size());
        assertEquals(1, gEmerg.getPresidentDiscardsRemaining());
        assertEquals(discardBefore + 1, gEmerg.getDiscardSize());

        gEmerg.presidentDiscardPolicy(0); // 3 -> 2: advances to LEGISLATIVE_CHANCELLOR
        assertEquals(GameState.LEGISLATIVE_CHANCELLOR, gEmerg.getState());
        assertEquals(2, gEmerg.getChancellorLegislativeChoices().size());
        assertEquals(discardBefore + 2, gEmerg.getDiscardSize());

        // 2. OPEN_BALLOT: public table must NOT mask votes during CHANCELLOR_VOTING
        Lobby lobby = new Lobby();
        lobby.setGameMode(GameMode.EPIC);
        String[] names = {"Ana", "Luis", "Eva", "Carlos", "Sofía"};
        for (int i = 0; i < names.length; i++) {
            lobby.addLocalPlayer(names[i], "111" + i, "p" + (i + 1));
        }
        lobby.startNewGame();
        for (String n : names) {
            lobby.ackRoleReveal(n);
        }
        SecretHitlerGame gOpen = lobby.game();
        gOpen.setActiveCrisisForTest(CrisisType.OPEN_BALLOT);
        String nom = gOpen.getEligibleChancellors().get(0);
        gOpen.nominateChancellor(nom);
        gOpen.registerVote(names[0], false);
        JSONObject pubOpen = GameToJSONConverter.convertPublicTable(lobby);
        assertEquals("OPEN_BALLOT", pubOpen.getString("activeCrisis"));
        assertFalse("OPEN_BALLOT must NOT mask false votes on public table",
                pubOpen.getJSONObject("userVotes").getBoolean(names[0]));

        // 3. TERM_AMNESTY: previous chancellor & president can be re-nominated immediately
        SecretHitlerGame gAmnesty = new SecretHitlerGame(makePlayers(6), GameMode.EPIC);
        List<Policy> amnestyBlues = PolicyCatalog.getAllLiberalPolicies();
        seedDrawTop(gAmnesty, amnestyBlues.get(0), amnestyBlues.get(1), amnestyBlues.get(2));
        // P0 is Round 1 president; nominate P2 so P1 becomes Round 2 president (neither P0 nor P2 is Round 2 president)
        gAmnesty.nominateChancellor("P2");
        passVoteUnanimously(gAmnesty);
        gAmnesty.presidentDiscardPolicy(0);
        gAmnesty.chancellorEnactPolicy(0);
        String prevPres = gAmnesty.getCurrentPresident(); // P0
        String prevChan = gAmnesty.getCurrentChancellor(); // P2
        gAmnesty.endPresidentialTerm();
        assertEquals("P1", gAmnesty.getCurrentPresident());

        // Without amnesty, both prevPres (6 living > 5) and prevChan are rejected
        assertFalse(gAmnesty.isEligibleChancellor(prevChan));
        assertFalse(gAmnesty.isEligibleChancellor(prevPres));

        // With TERM_AMNESTY, both are allowed!
        gAmnesty.setActiveCrisisForTest(CrisisType.TERM_AMNESTY);
        assertTrue(gAmnesty.isEligibleChancellor(prevChan));
        assertTrue(gAmnesty.isEligibleChancellor(prevPres));
        gAmnesty.nominateChancellor(prevChan);
        assertEquals(GameState.CHANCELLOR_VOTING, gAmnesty.getState());

        // 4. PRESS_LEAK: exposes top card of draw deck in public JSON only while active
        SecretHitlerGame gLeak = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        assertNull(gLeak.getLeakedTopPolicy());
        gLeak.setActiveCrisisForTest(CrisisType.PRESS_LEAK);
        Policy leaked = gLeak.getLeakedTopPolicy();
        assertNotNull(leaked);
        assertEquals(gLeak.getDrawDeckForTest().peek(0).getId(), leaked.getId());
        JSONObject leakJson = GameToJSONConverter.convert(gLeak, "P0");
        assertEquals(leaked.getId(), leakJson.getJSONObject("leakedTopPolicy").getString("id"));
        assertEquals(leaked.getTitle(), leakJson.getJSONObject("leakedTopPolicy").getString("title"));

        // 5. Natural trigger on electionTracker == 2 + automatic clearing after 1 round
        SecretHitlerGame gTrigger = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        assertEquals(CrisisType.NONE, gTrigger.getActiveCrisis());
        // Fail vote 1 -> tracker = 1, no crisis
        gTrigger.nominateChancellor("P1");
        failVoteUnanimously(gTrigger);
        assertEquals(1, gTrigger.getElectionTracker());
        assertEquals(CrisisType.NONE, gTrigger.getPendingCrisis());
        gTrigger.endPresidentialTerm();
        assertEquals(CrisisType.NONE, gTrigger.getActiveCrisis());

        // Fail vote 2 -> tracker = 2 -> triggers pendingCrisis!
        gTrigger.nominateChancellor(gTrigger.getEligibleChancellors().get(0));
        failVoteUnanimously(gTrigger);
        assertEquals(2, gTrigger.getElectionTracker());
        CrisisType triggered = gTrigger.getPendingCrisis();
        assertNotEquals(CrisisType.NONE, triggered);
        gTrigger.endPresidentialTerm();
        assertEquals(triggered, gTrigger.getActiveCrisis());
        assertEquals(CrisisType.NONE, gTrigger.getPendingCrisis());

        // Complete that crisis round (fail vote 3 -> chaos top-deck, resets tracker to 0)
        gTrigger.nominateChancellor(gTrigger.getEligibleChancellors().get(0));
        failVoteUnanimously(gTrigger);
        assertEquals(0, gTrigger.getElectionTracker());
        assertEquals(1, gTrigger.getRoundHistory().size());
        assertTrue(gTrigger.getRoundHistory().get(0).isByChaos());
        gTrigger.endPresidentialTerm();
        assertEquals("Crisis must clear after lasting 1 full round", CrisisType.NONE, gTrigger.getActiveCrisis());

        // 6. Natural midgame trigger when total enacted policies first reaches 4
        SecretHitlerGame gMid = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);
        List<Policy> blues = PolicyCatalog.getAllLiberalPolicies();
        gMid.getBoardForTest().enactPolicy(blues.get(0));
        gMid.getBoardForTest().enactPolicy(blues.get(1));
        gMid.getBoardForTest().enactPolicy(blues.get(2)); // 3 total
        assertEquals(CrisisType.NONE, gMid.getPendingCrisis());
        seedAndEnact(gMid, Policy.Type.LIBERAL); // 4th total!
        assertNotEquals("4th total enacted policy must trigger midgame crisis",
                CrisisType.NONE, gMid.getPendingCrisis());
    }

    @Test
    public void testRoundRecordDeclarationsAndContradictionDetection() {
        SecretHitlerGame game = new SecretHitlerGame(makePlayers(5), GameMode.EPIC);

        // Round 1: enact Red normally; President declares 2R1A, Chancellor declares 1R1A -> consistent
        seedAndEnact(game, Policy.Type.FASCIST);
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());
        String p1 = game.getCurrentPresident();
        String c1 = game.getCurrentChancellor();
        assertTrue(game.canPlayerDeclare(p1));
        assertTrue(game.canPlayerDeclare(c1));

        game.registerDeclaration(p1, "2R1A");
        assertFalse(game.canPlayerDeclare(p1));
        game.registerDeclaration(c1, "1R1A");
        assertFalse(game.canPlayerDeclare(c1));

        RoundRecord rec1 = game.getRoundHistory().get(0);
        assertEquals(1, rec1.getRound());
        assertEquals(p1, rec1.getPresident());
        assertEquals(c1, rec1.getChancellor());
        assertFalse(rec1.isByChaos());
        assertEquals("2R1A", rec1.getPresidentClaim());
        assertEquals("1R1A", rec1.getChancellorClaim());
        assertFalse("2R1A + 1R1A with Red enacted is consistent", rec1.isContradiction());
        assertTrue("EPIC votes must be secret (Urna Blindada)", rec1.isVotesSecret());
        assertEquals(0, rec1.getVotes().size());
        assertEquals(5, rec1.getYesCount() + rec1.getNoCount());

        game.endPresidentialTerm();

        // Round 2: enact Red (triggers INVESTIGATE at Red #2); President lies "3R", Chancellor says "1R1A" -> CONTRADICTION!
        seedAndEnact(game, Policy.Type.FASCIST);
        assertEquals(GameState.PRESIDENTIAL_POWER_INVESTIGATE, game.getState());
        String invTarget = game.getPlayerList().stream()
                .map(Player::getUsername)
                .filter(u -> !u.equals(game.getCurrentPresident()))
                .findFirst().orElseThrow();
        game.investigatePlayer(invTarget);
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());

        String p2 = game.getCurrentPresident();
        String c2 = game.getCurrentChancellor();
        game.registerDeclaration(p2, "3R");
        game.registerDeclaration(c2, "1R1A");

        RoundRecord rec2 = game.getRoundHistory().get(1);
        assertTrue("Chancellor claiming 1A when President claimed 3R must flag contradiction",
                rec2.isContradiction());

        game.endPresidentialTerm();

        // Round 3: enact Blue during EMERGENCY_DRAW (4 cards) -> President declares 4R (0 Blue!) -> CONTRADICTION!
        game.setActiveCrisisForTest(CrisisType.EMERGENCY_DRAW);
        seedAndEnact(game, Policy.Type.LIBERAL);
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());
        String p3 = game.getCurrentPresident();
        String c3 = game.getCurrentChancellor();

        // 3-card claim must be rejected when President drew 4 cards
        try {
            game.registerDeclaration(p3, "3R");
            fail("Expected 3-card claim to fail on 4-card EMERGENCY_DRAW round");
        } catch (IllegalArgumentException expected) {
            // expected
        }
        game.registerDeclaration(p3, "4R");
        RoundRecord rec3 = game.getRoundHistory().get(2);
        assertEquals(4, rec3.getPresidentDrawSize());
        assertTrue("President claiming 4R when Blue was enacted must flag contradiction",
                rec3.isContradiction());
        game.registerDeclaration(c3, "2A");
        assertTrue(rec3.isContradiction());
    }

    @Test
    public void testEpicLobbySerializationRoundtrip() throws Exception {
        Lobby lobby = new Lobby();
        lobby.setGameMode(GameMode.EPIC);
        lobby.addLocalPlayer("Ana", "1234", "p1");
        lobby.startNewGame();
        lobby.ackRoleReveal("Ana");

        assertEquals("Hitler", lobby.getDictatorName());
        assertEquals(GameMode.EPIC, lobby.getGameMode());
        assertEquals(GameMode.EPIC, lobby.game().getGameMode());

        // Enact one policy + register a declaration + set crisis
        SecretHitlerGame game = lobby.game();
        game.setActiveCrisisForTest(CrisisType.PRESS_LEAK);
        seedAndEnact(game, Policy.Type.FASCIST);
        game.registerDeclaration(game.getCurrentPresident(), "3A"); // deliberate contradiction

        String serialized = LobbyStore.serializeLobby(lobby);
        Lobby restored = LobbyStore.deserializeLobby(serialized);

        assertEquals("Hitler", restored.getDictatorName());
        assertEquals(GameMode.EPIC, restored.getGameMode());
        SecretHitlerGame restoredGame = restored.game();
        assertEquals(GameMode.EPIC, restoredGame.getGameMode());
        assertEquals(CrisisType.PRESS_LEAK, restoredGame.getActiveCrisis());
        assertNotNull(restoredGame.getLeakedTopPolicy());
        assertEquals(1, restoredGame.getRoundHistory().size());
        assertEquals("3A", restoredGame.getRoundHistory().get(0).getPresidentClaim());
        assertTrue(restoredGame.getRoundHistory().get(0).isContradiction());
        assertEquals(1, restoredGame.getEnactedFascistPolicies().size());
        assertNotNull(restoredGame.getLastEnactedPolicyCard());
    }

    @Test
    public void testCpuPlayersCompleteFullEpicGames() {
        int gamesToSimulate = 300;
        Random rng = new Random(42L);
        Map<GameState, Integer> winCounts = new EnumMap<>(GameState.class);
        int gamesWithDeclarations = 0;
        int gamesWithCrises = 0;

        for (int g = 0; g < gamesToSimulate; g++) {
            int numPlayers = 5 + (g % 6); // covers 5, 6, 7, 8, 9, 10
            List<String> players = makePlayers(numPlayers);
            Collections.shuffle(players, rng);
            SecretHitlerGame game = new SecretHitlerGame(players, GameMode.EPIC);

            List<CpuPlayer> cpus = new ArrayList<>();
            for (String p : players) {
                CpuPlayer cpu = new CpuPlayer(p);
                cpu.initialize(game);
                cpus.add(cpu);
            }

            boolean sawCrisis = false;
            int safety = 4000;
            while (!game.hasGameFinished() && safety-- > 0) {
                if (game.getActiveCrisis() != CrisisType.NONE) {
                    sawCrisis = true;
                }
                for (CpuPlayer cpu : cpus) {
                    cpu.update(game);
                }
                boolean acted = false;
                for (CpuPlayer cpu : cpus) {
                    if (cpu.act(game)) {
                        acted = true;
                        break;
                    }
                }
                assertTrue("No CPU could act in state " + game.getState(), acted);
            }
            assertTrue("EPIC game did not finish within step limit (state=" + game.getState() + ")",
                    game.hasGameFinished());

            if (sawCrisis) {
                gamesWithCrises++;
            }
            boolean hasDecl = game.getRoundHistory().stream()
                    .anyMatch(r -> r.getPresidentClaim() != null || r.getChancellorClaim() != null);
            if (hasDecl) {
                gamesWithDeclarations++;
            }
            winCounts.merge(game.getState(), 1, Integer::sum);
        }

        assertTrue("Expected crises to trigger across simulated EPIC games", gamesWithCrises > 50);
        assertTrue("Expected CPUs to submit Libro de Actas declarations", gamesWithDeclarations > 200);
        assertTrue("Expected multiple victory types across EPIC games", winCounts.size() >= 2);
    }
}
