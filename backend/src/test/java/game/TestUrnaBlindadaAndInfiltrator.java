package game;

import game.datastructures.Identity;
import game.datastructures.Player;
import game.datastructures.Policy;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;
import server.util.GameToJSONConverter;
import server.util.Lobby;

import java.lang.reflect.Field;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class TestUrnaBlindadaAndInfiltrator {

    private static final List<String> FIVE_PLAYERS = Arrays.asList("Ana", "Beto", "Ciro", "Dani", "Eva");

    private static void setField(Object target, String name, Object value) throws Exception {
        Class<?> cls = target.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField(name);
                f.setAccessible(true);
                f.set(target, value);
                return;
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            }
        }
        throw new NoSuchFieldException("Field not found: " + name);
    }

    private static void voteAll(SecretHitlerGame game, Map<String, Boolean> votes) {
        for (Player p : game.getPlayerList()) {
            if (p.isAlive() && !game.hasPlayerVoted(p.getUsername())) {
                game.registerVote(p.getUsername(), votes.getOrDefault(p.getUsername(), Boolean.TRUE));
            }
        }
    }

    private static void passOneGovernmentAndEnact(SecretHitlerGame game, Policy.Type preferred) {
        if (game.getState() == GameState.CHANCELLOR_NOMINATION) {
            for (Player p : game.getPlayerList()) {
                if (game.isEligibleChancellor(p.getUsername())) {
                    game.nominateChancellor(p.getUsername());
                    break;
                }
            }
        }
        if (game.getState() == GameState.CHANCELLOR_VOTING) {
            voteAll(game, Map.of("Ana", true, "Beto", true, "Ciro", true, "Dani", false, "Eva", false));
        }
        if (game.getState() == GameState.LEGISLATIVE_PRESIDENT) {
            while (game.getState() == GameState.LEGISLATIVE_PRESIDENT) {
                List<Policy> hand = game.getPresidentLegislativeChoices();
                int discardIdx = 0;
                for (int i = 0; i < hand.size(); i++) {
                    if (hand.get(i).getType() != preferred) {
                        discardIdx = i;
                        break;
                    }
                }
                game.presidentDiscardPolicy(discardIdx);
            }
        }
        if (game.getState() == GameState.LEGISLATIVE_CHANCELLOR) {
            List<Policy> hand = game.getChancellorLegislativeChoices();
            int enactIdx = 0;
            for (int i = 0; i < hand.size(); i++) {
                if (hand.get(i).getType() == preferred) {
                    enactIdx = i;
                    break;
                }
            }
            game.chancellorEnactPolicy(enactIdx);
        }
    }

    @Test
    public void epicModeVotesAreSecretByDefaultAndOpenOnlyInOpenBallotCrisis() throws Exception {
        SecretHitlerGame game = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        assertTrue(game.isCurrentVoteSecret());

        passOneGovernmentAndEnact(game, Policy.Type.LIBERAL);
        assertTrue(game.hasLastVoteTally());
        assertTrue(game.isLastVoteSecret());
        assertEquals(3, game.getLastVoteYesCount());
        assertEquals(2, game.getLastVoteNoCount());

        JSONObject json = GameToJSONConverter.convert(game, "Ana");
        assertTrue(json.getBoolean("votesSecret"));
        assertTrue(json.getBoolean("lastVoteSecret"));
        assertEquals(3, json.getInt("lastVoteYesCount"));
        assertEquals(2, json.getInt("lastVoteNoCount"));

        // Individual vote values must be masked as true (only indicating voted)
        JSONObject userVotes = json.getJSONObject("userVotes");
        for (String key : userVotes.keySet()) {
            assertTrue("Secret vote must not expose false/no value for " + key, userVotes.getBoolean(key));
        }

        // Round history must carry tally and empty votes map
        JSONArray history = json.getJSONArray("roundHistory");
        assertEquals(1, history.length());
        JSONObject rec = history.getJSONObject(0);
        assertTrue(rec.getBoolean("votesSecret"));
        assertEquals(3, rec.getInt("yesCount"));
        assertEquals(2, rec.getInt("noCount"));
        assertEquals(0, rec.getJSONObject("votes").length());

        // Now force OPEN_BALLOT crisis for one round
        setField(game, "activeCrisis", CrisisType.OPEN_BALLOT);
        assertFalse(game.isCurrentVoteSecret());
        setField(game, "state", GameState.POST_LEGISLATIVE);
        game.endPresidentialTerm();
        // endPresidentialTerm promotes pendingCrisis -> activeCrisis, so set activeCrisis right after
        setField(game, "activeCrisis", CrisisType.OPEN_BALLOT);
        assertFalse(game.isCurrentVoteSecret());

        for (Player p : game.getPlayerList()) {
            if (game.isEligibleChancellor(p.getUsername())) {
                game.nominateChancellor(p.getUsername());
                break;
            }
        }
        voteAll(game, Map.of("Ana", true, "Beto", true, "Ciro", true, "Dani", false, "Eva", false));

        JSONObject openJson = GameToJSONConverter.convert(game, "Ana");
        assertFalse(openJson.getBoolean("votesSecret"));
        assertFalse(openJson.getBoolean("lastVoteSecret"));
        assertFalse(openJson.getJSONObject("userVotes").getBoolean("Dani"));
        assertFalse(openJson.getJSONObject("userVotes").getBoolean("Eva"));
    }

    @Test
    public void classicModeRemainsPublic() {
        SecretHitlerGame game = new SecretHitlerGame(FIVE_PLAYERS, GameMode.CLASSIC);
        assertFalse(game.isCurrentVoteSecret());
        assertFalse(game.hasInfiltratorRole());

        passOneGovernmentAndEnact(game, Policy.Type.LIBERAL);
        assertFalse(game.isLastVoteSecret());

        JSONObject json = GameToJSONConverter.convert(game, "Ana");
        assertFalse(json.getBoolean("votesSecret"));
        assertFalse(json.getJSONObject("userVotes").getBoolean("Dani"));

        JSONObject rec = json.getJSONArray("roundHistory").getJSONObject(0);
        assertFalse(rec.getBoolean("votesSecret"));
        assertEquals(5, rec.getJSONObject("votes").length());
    }

    @Test
    public void fivePlayerEpicAssignsInfiltratorAndMasksFromFascistAndInvestigation() throws Exception {
        SecretHitlerGame game = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        int liberals = 0, fascists = 0, hitlers = 0, infiltrators = 0;
        Player infiltrator = null, fascist = null;

        for (Player p : game.getPlayerList()) {
            switch (p.getIdentity()) {
                case LIBERAL: liberals++; break;
                case FASCIST: fascists++; fascist = p; break;
                case HITLER: hitlers++; break;
                case INFILTRATOR: infiltrators++; infiltrator = p; break;
                default: fail("Unexpected identity: " + p.getIdentity());
            }
        }

        assertEquals(2, liberals);
        assertEquals(1, fascists);
        assertEquals(1, hitlers);
        assertEquals(1, infiltrators);
        assertNotNull(infiltrator);
        assertNotNull(fascist);
        assertFalse(infiltrator.isFascist());

        // Investigation returns LIBERAL for Infiltrator
        setField(game, "state", GameState.PRESIDENTIAL_POWER_INVESTIGATE);
        Identity investigated = game.investigatePlayer(infiltrator.getUsername());
        assertEquals(Identity.LIBERAL, investigated);

        // Fascist viewer sees Infiltrator as LIBERAL before game ends
        JSONObject fascistView = GameToJSONConverter.convert(game, fascist.getUsername());
        assertEquals("LIBERAL", fascistView.getJSONObject("players")
                .getJSONObject(infiltrator.getUsername()).getString("id"));

        // Infiltrator sees own true role
        JSONObject infView = GameToJSONConverter.convert(game, infiltrator.getUsername());
        assertEquals("INFILTRATOR", infView.getJSONObject("players")
                .getJSONObject(infiltrator.getUsername()).getString("id"));
    }

    @Test
    public void oathTriggersOnFirstExecutionOrFourthRedAndAllowsWinEvenIfExecutedAfter() throws Exception {
        SecretHitlerGame game = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        Player infiltrator = game.getInfiltratorPlayer();
        Player liberal = game.getPlayerList().stream()
                .filter(p -> p.getIdentity() == Identity.LIBERAL).findFirst().orElseThrow();

        // Trigger via 1st execution
        setField(game, "state", GameState.PRESIDENTIAL_POWER_EXECUTION);
        game.executePlayer(liberal.getUsername());
        assertEquals(GameState.INFILTRATOR_OATH, game.getState());
        assertTrue(game.isInfiltratorOathTriggered());
        assertFalse(game.isInfiltratorOathSealed());

        // Swear to FASCIST
        game.swearInfiltratorOath(infiltrator.getUsername(), Identity.FASCIST);
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());
        assertTrue(game.isInfiltratorOathSealed());
        assertEquals(Identity.FASCIST, infiltrator.getSwornAlliance());

        // Irreversible
        try {
            infiltrator.setSwornAlliance(Identity.LIBERAL);
            fail("Expected IllegalStateException for irreversible oath");
        } catch (IllegalStateException expected) {
            // ok
        }

        // Execute the Infiltrator AFTER swearing, then Fascists win
        setField(game, "state", GameState.PRESIDENTIAL_POWER_EXECUTION);
        game.executePlayer(infiltrator.getUsername());
        assertFalse(infiltrator.isAlive());
        // Should NOT re-trigger oath
        assertEquals(GameState.POST_LEGISLATIVE, game.getState());

        setField(game, "state", GameState.FASCIST_VICTORY_POLICY);
        assertTrue(game.didPlayerWin(infiltrator.getUsername()));

        JSONObject endJson = GameToJSONConverter.convert(game, liberal.getUsername());
        JSONObject endInf = endJson.getJSONObject("players").getJSONObject(infiltrator.getUsername());
        assertEquals("INFILTRATOR", endInf.getString("id"));
        assertEquals("FASCIST", endInf.getString("swornAlliance"));
        assertTrue(endInf.getBoolean("won"));
    }

    @Test
    public void infiltratorLosesIfGameEndsBeforeOathAndBotSwearsAutomatically() throws Exception {
        // Case 1: Ends before oath
        SecretHitlerGame game1 = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        Player inf1 = game1.getInfiltratorPlayer();
        setField(game1, "state", GameState.LIBERAL_VICTORY_POLICY);
        assertFalse(inf1.hasSwornOath());
        assertFalse(game1.didPlayerWin(inf1.getUsername()));

        // Case 2: Triggers on 4th red policy and CpuPlayer swears automatically
        SecretHitlerGame game2 = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        Player inf2 = game2.getInfiltratorPlayer();
        CpuPlayer bot = new CpuPlayer(inf2.getUsername());
        bot.initialize(game2);

        Object board = getField(game2, "board");
        for (int i = 0; i < 3; i++) {
            ((game.datastructures.board.Board) board).enactPolicy(new Policy(Policy.Type.FASCIST, "R" + i, "t", "d"));
        }
        setField(game2, "state", GameState.LEGISLATIVE_CHANCELLOR);
        setField(game2, "legislativePolicies", new java.util.ArrayList<>(Arrays.asList(
                new Policy(Policy.Type.FASCIST, "R4", "t", "d"),
                new Policy(Policy.Type.LIBERAL, "L1", "t", "d")
        )));
        game2.chancellorEnactPolicy(0);

        assertEquals(GameState.INFILTRATOR_OATH, game2.getState());
        assertTrue(bot.act(game2));
        assertTrue(inf2.hasSwornOath());
        assertTrue(game2.isInfiltratorOathSealed());
        // Should resume to PRESIDENTIAL_POWER_ELECTION (red policy #4 power in EpicBoard)
        assertEquals(GameState.PRESIDENTIAL_POWER_ELECTION, game2.getState());
    }

    @Test
    public void publicTableDoesNotLeakInfiltratorDuringOath() throws Exception {
        Lobby lobby = new Lobby();
        lobby.setGameMode(GameMode.EPIC);
        lobby.addLocalPlayer("Ana", "1111", "p1");
        lobby.addLocalPlayer("Beto", "2222", "p2");
        lobby.addLocalPlayer("Ciro", "3333", "p3");
        lobby.addLocalPlayer("Dani", "4444", "p4");
        lobby.addLocalPlayer("Eva", "5555", "p5");
        lobby.startNewGame();

        Player inf = lobby.game().getInfiltratorPlayer();
        lobby.ackRoleReveal("Ana");
        lobby.ackRoleReveal("Beto");
        lobby.ackRoleReveal("Ciro");
        lobby.ackRoleReveal("Dani");
        lobby.ackRoleReveal("Eva");

        setField(lobby.game(), "state", GameState.INFILTRATOR_OATH);
        JSONObject table = GameToJSONConverter.convertPublicTable(lobby);
        assertTrue(table.getBoolean("infiltratorOathPending"));
        assertEquals(0, table.getJSONObject("pendingLocalActions").length());

        // Non-infiltrator private view does NOT get INFILTRATOR_OATH
        String nonInf = FIVE_PLAYERS.stream().filter(n -> !n.equals(inf.getUsername())).findFirst().orElseThrow();
        JSONObject otherPrivate = GameToJSONConverter.convertPrivateView(lobby, nonInf, "tok");
        assertEquals("", otherPrivate.getString("pendingAction"));

        // Actual infiltrator private view DOES get INFILTRATOR_OATH
        JSONObject infPrivate = GameToJSONConverter.convertPrivateView(lobby, inf.getUsername(), "tok");
        assertEquals("INFILTRATOR_OATH", infPrivate.getString("pendingAction"));
    }

    @Test
    public void balanceAAndBAndPublicInfiltratorReveal() throws Exception {
        // 1. 5-player EPIC balanced deck: 11 Blue / 13 Red = 24
        SecretHitlerGame game = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        assertEquals(24, game.getDrawSize() + game.getDiscardSize());
        game.datastructures.Deck drawDeck = (game.datastructures.Deck) getField(game, "draw");
        int blues = 0, reds = 0;
        for (int i = 0; i < drawDeck.getSize(); i++) {
            if (drawDeck.peek(i).getType() == Policy.Type.LIBERAL) blues++;
            else reds++;
        }
        assertEquals(11, blues);
        assertEquals(13, reds);

        // 2. Strategy B: 2nd blue policy triggers Auditoría Abierta
        Object board = getField(game, "board");
        ((game.datastructures.board.Board) board).enactPolicy(new Policy(Policy.Type.LIBERAL, "LB1", "t", "d"));
        setField(game, "state", GameState.LEGISLATIVE_CHANCELLOR);
        setField(game, "legislativePolicies", new java.util.ArrayList<>(Arrays.asList(
                new Policy(Policy.Type.LIBERAL, "LB2", "t", "d"),
                new Policy(Policy.Type.FASCIST, "RF1", "t", "d")
        )));
        int expectedTopBlues = 0;
        for (int i = 0; i < Math.min(3, drawDeck.getSize()); i++) {
            if (drawDeck.peek(i).getType() == Policy.Type.LIBERAL) expectedTopBlues++;
        }
        game.chancellorEnactPolicy(0);
        assertTrue(game.isOpenAuditDone());
        assertEquals(expectedTopBlues, game.getOpenAuditBlueCount());

        // 3. Public reveal + Strategy A (FASCIST oath -> +2 blues + blueSafeguardActive)
        Player inf = game.getInfiltratorPlayer();
        int drawBeforeOath = game.getDrawSize();
        setField(game, "state", GameState.INFILTRATOR_OATH);
        game.swearInfiltratorOath(inf.getUsername(), Identity.FASCIST);
        assertEquals(inf.getUsername(), game.getRevealedInfiltratorName());
        assertEquals(Identity.FASCIST, game.getRevealedInfiltratorAlliance());
        assertEquals(drawBeforeOath + 2, game.getDrawSize());
        assertTrue(game.isBlueSafeguardActive());

        // Non-infiltrator sees revealed role & alliance in JSON immediately
        String other = FIVE_PLAYERS.stream().filter(n -> !n.equals(inf.getUsername())).findFirst().orElseThrow();
        JSONObject otherJson = GameToJSONConverter.convert(game, other);
        assertEquals(inf.getUsername(), otherJson.getString("revealedInfiltratorName"));
        assertEquals("FASCIST", otherJson.getString("revealedInfiltratorAlliance"));
        JSONObject otherInfObj = otherJson.getJSONObject("players").getJSONObject(inf.getUsername());
        assertEquals("INFILTRATOR", otherInfObj.getString("id"));
        assertEquals("FASCIST", otherInfObj.getString("swornAlliance"));

        // Safeguard absorbs 1 rejected election without advancing electionTracker
        setField(game, "state", GameState.POST_LEGISLATIVE);
        game.endPresidentialTerm();
        for (Player p : game.getPlayerList()) {
            if (game.isEligibleChancellor(p.getUsername())) {
                game.nominateChancellor(p.getUsername());
                break;
            }
        }
        int trackerBefore = game.getElectionTracker();
        voteAll(game, Map.of("Ana", false, "Beto", false, "Ciro", false, "Dani", false, "Eva", false));
        assertEquals(trackerBefore, game.getElectionTracker());
        assertFalse(game.isBlueSafeguardActive());
        assertTrue(game.wasLastVoteSafeguarded());

        // 4. Strategy A (LIBERAL oath -> auto Escudo Constitucional on exposed Infiltrator)
        SecretHitlerGame gameLib = new SecretHitlerGame(FIVE_PLAYERS, GameMode.EPIC);
        Player infLib = gameLib.getInfiltratorPlayer();
        setField(gameLib, "state", GameState.INFILTRATOR_OATH);
        gameLib.swearInfiltratorOath(infLib.getUsername(), Identity.LIBERAL);
        assertEquals(infLib.getUsername(), gameLib.getProtectedPlayer());
        assertEquals(Identity.LIBERAL, gameLib.getRevealedInfiltratorAlliance());
    }

    private static Object getField(Object target, String name) throws Exception {
        Class<?> cls = target.getClass();
        while (cls != null) {
            try {
                Field f = cls.getDeclaredField(name);
                f.setAccessible(true);
                return f.get(target);
            } catch (NoSuchFieldException ignored) {
                cls = cls.getSuperclass();
            }
        }
        throw new NoSuchFieldException("Field not found: " + name);
    }
}
