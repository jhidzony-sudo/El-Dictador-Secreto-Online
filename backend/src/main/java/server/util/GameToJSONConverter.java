package server.util;

import game.CrisisType;
import game.GameState;
import game.RoundRecord;
import game.SecretHitlerGame;
import game.datastructures.Identity;
import game.datastructures.Player;
import game.datastructures.Policy;
import org.json.JSONArray;
import org.json.JSONObject;
import server.SecretHitlerServer;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Converts a {@link SecretHitlerGame} or {@link Lobby} into JSON packets for
 * remote players, the public Center-of-Table display, and PIN-unlocked private views.
 */
public class GameToJSONConverter {

    /**
     * Creates a player-specific JSON representation of a {@link SecretHitlerGame}.
     */
    public static JSONObject convert(SecretHitlerGame game, String userName) {
        return convert(game, userName, Lobby.DICTATOR_NAME);
    }

    /**
     * Creates a player-specific JSON representation of a {@link SecretHitlerGame}.
     */
    public static JSONObject convert(SecretHitlerGame game, String userName, String dictatorName) {
        if (game == null) {
            throw new NullPointerException("game must not be null");
        }

        JSONObject out = new JSONObject();
        JSONObject playerData = new JSONObject();
        List<Player> playerList = game.getPlayerList();
        String[] playerOrder = new String[playerList.size()];

        // Players should only be shown all roles under specific circumstances.
        // In EPIC mode, Hitler is always blind (doesHitlerKnowFascists() == false).
        Identity role = game.getPlayer(userName).getIdentity();
        boolean showAllRoles = game.hasGameFinished() || role == Identity.FASCIST
                || (role == Identity.HITLER && game.doesHitlerKnowFascists());

        boolean gameFinished = game.hasGameFinished();
        for (int i = 0; i < playerList.size(); i++) {
            JSONObject playerObj = new JSONObject();
            Player player = playerList.get(i);
            boolean isSelf = player.getUsername().equals(userName);

            boolean isSwornInfiltrator = player.isInfiltrator() && player.hasSwornOath();
            playerObj.put("alive", player.isAlive());
            if (isSelf || showAllRoles || isSwornInfiltrator) {
                Identity shownId = player.getIdentity();
                if (!gameFinished && !isSelf && !isSwornInfiltrator && shownId == Identity.INFILTRATOR) {
                    // Authoritarians / Hitler must never discover who El Infiltrado is before oath reveal
                    shownId = Identity.LIBERAL;
                }
                playerObj.put("id", shownId.toString());
            }
            if ((isSelf || gameFinished || isSwornInfiltrator) && player.hasSwornOath()) {
                playerObj.put("swornAlliance", player.getSwornAlliance().toString());
            }
            if (gameFinished) {
                playerObj.put("won", game.didPlayerWin(player.getUsername()));
            }
            playerObj.put("investigated", player.hasBeenInvestigated());

            playerData.put(player.getUsername(), playerObj);
            playerOrder[i] = player.getUsername();
        }

        out.put("players", playerData);
        out.put("playerOrder", new JSONArray(playerOrder));
        putCommonPublicFields(out, game, false);
        out.put("dictatorName", dictatorName != null ? dictatorName : Lobby.DICTATOR_NAME);
        out.put("canDeclare", game.canPlayerDeclare(userName));

        if (game.getState() == GameState.LEGISLATIVE_PRESIDENT
                && userName != null && userName.equals(game.getCurrentPresident())) {
            List<Policy> presPolicies = game.getPresidentLegislativeChoices();
            out.put("presidentChoices", new JSONArray(convertPolicyListToStringArray(presPolicies)));
            out.put("presidentChoiceCards", convertPolicyListToCardArray(presPolicies));
            out.put("presidentDiscardsRemaining", game.getPresidentDiscardsRemaining());
        }
        if (game.getState() == GameState.LEGISLATIVE_CHANCELLOR
                && userName != null && userName.equals(game.getCurrentChancellor())) {
            List<Policy> chanPolicies = game.getChancellorLegislativeChoices();
            out.put("chancellorChoices", new JSONArray(convertPolicyListToStringArray(chanPolicies)));
            out.put("chancellorChoiceCards", convertPolicyListToCardArray(chanPolicies));
        }
        if (game.getState() == GameState.PRESIDENTIAL_POWER_PEEK
                && userName != null && userName.equals(game.getCurrentPresident())) {
            List<Policy> peekPolicies = game.getPeek();
            out.put("peek", new JSONArray(convertPolicyListToStringArray(peekPolicies)));
            out.put("peekCards", convertPolicyListToCardArray(peekPolicies));
        }
        if (game.getState() == GameState.PRESIDENTIAL_POWER_BLUE_AUDIT
                && userName != null && userName.equals(game.getCurrentPresident())) {
            List<Policy> auditPolicies = game.getBlueAuditCards();
            out.put("auditCards", convertPolicyListToCardArray(auditPolicies));
        }

        return out;
    }

    /**
     * Converts the current game in {@code lobby} into a strictly sanitized PUBLIC
     * JSON packet for the Center-of-Table screen.
     *
     * <p>NEVER includes secret player roles ({@code players[x].id}) while the match
     * is in progress, and NEVER includes {@code presidentChoices}, {@code presidentChoiceCards},
     * {@code chancellorChoices}, {@code chancellorChoiceCards}, {@code peek}, {@code peekCards},
     * or {@code auditCards}. Reveals {@code players[x].id} ONLY once {@code game.hasGameFinished()}
     * is {@code true}.
     */
    public static JSONObject convertPublicTable(Lobby lobby) {
        if (lobby == null) {
            throw new NullPointerException("lobby must not be null");
        }
        SecretHitlerGame game = lobby.game();
        JSONObject out = new JSONObject();
        out.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_GAME_STATE);

        JSONObject playerData = new JSONObject();
        List<Player> playerList = game.getPlayerList();
        String[] playerOrder = new String[playerList.size()];
        boolean revealRoles = game.hasGameFinished();

        for (int i = 0; i < playerList.size(); i++) {
            JSONObject playerObj = new JSONObject();
            Player player = playerList.get(i);

            boolean isSwornInfiltrator = player.isInfiltrator() && player.hasSwornOath();
            playerObj.put("alive", player.isAlive());
            playerObj.put("investigated", player.hasBeenInvestigated());
            if (revealRoles || isSwornInfiltrator) {
                playerObj.put("id", player.getIdentity().toString());
                if (player.hasSwornOath()) {
                    playerObj.put("swornAlliance", player.getSwornAlliance().toString());
                }
            }
            if (revealRoles) {
                playerObj.put("won", game.didPlayerWin(player.getUsername()));
            }

            playerData.put(player.getUsername(), playerObj);
            playerOrder[i] = player.getUsername();
        }

        out.put("players", playerData);
        out.put("playerOrder", new JSONArray(playerOrder));
        putCommonPublicFields(out, game, true);
        out.put("canDeclare", game.hasAnyPendingDeclaration());

        out.put("icon", new JSONObject(lobby.getUsernameToIconMap()));
        out.put("isTableView", true);
        out.put("dictatorName", lobby.getDictatorName());
        out.put("localPlayers", new JSONArray(lobby.getLocalPlayers()));
        out.put("unseenRolePlayers", new JSONArray(lobby.getUnseenRolePlayers()));
        // Never leak who El Infiltrado is via pendingLocalActions on the public table screen
        Map<String, String> publicPending = lobby.getPendingLocalActions();
        publicPending.entrySet().removeIf(e -> "INFILTRATOR_OATH".equals(e.getValue()));
        out.put("pendingLocalActions", new JSONObject(publicPending));
        out.put("disconnectedPlayers", new JSONArray(lobby.getDisconnectedPlayers()));
        out.put("expiresAt", lobby.getTimeout());

        return out;
    }

    /**
     * Builds the PIN-authenticated private view packet for a specific local tabletop player.
     */
    public static JSONObject convertPrivateView(Lobby lobby, String playerName, String unlockToken) {
        if (lobby == null) {
            throw new NullPointerException("lobby must not be null");
        }
        SecretHitlerGame game = lobby.game();
        if (playerName == null || !game.hasPlayer(playerName)) {
            throw new IllegalArgumentException("Player '" + playerName + "' is not in the current game.");
        }

        JSONObject playerGameState = convert(game, playerName, lobby.getDictatorName());
        playerGameState.put("icon", new JSONObject(lobby.getUsernameToIconMap()));
        playerGameState.put("isTableView", false);
        playerGameState.put("localPlayers", new JSONArray(lobby.getLocalPlayers()));
        playerGameState.put("disconnectedPlayers", new JSONArray(lobby.getDisconnectedPlayers()));
        playerGameState.put("expiresAt", lobby.getTimeout());

        Map<String, String> pendingActions = lobby.getPendingLocalActions();
        String pendingAction = pendingActions.getOrDefault(playerName, "");
        Player targetPlayer = game.getPlayer(playerName);
        if (game.getState() == GameState.INFILTRATOR_OATH
                && targetPlayer.isInfiltrator()
                && targetPlayer.isAlive()
                && !targetPlayer.hasSwornOath()
                && !lobby.needsRoleReveal(playerName)) {
            pendingAction = "INFILTRATOR_OATH";
        }

        JSONObject out = new JSONObject();
        out.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_PRIVATE_VIEW);
        out.put("target", playerName);
        out.put("unlockToken", unlockToken);
        out.put("role", targetPlayer.getIdentity().toString());
        if (targetPlayer.hasSwornOath()) {
            out.put("swornAlliance", targetPlayer.getSwornAlliance().toString());
        }
        out.put("dictatorName", lobby.getDictatorName());
        out.put("needsRoleReveal", lobby.needsRoleReveal(playerName));
        out.put("pendingAction", pendingAction);
        out.put("canVeto", game.isVetoUnlocked() && !game.didVetoOccurThisTurn());
        out.put("canDeclare", game.canPlayerDeclare(playerName));
        out.put("gameState", playerGameState);
        return out;
    }

    private static void putCommonPublicFields(JSONObject out, SecretHitlerGame game, boolean maskActiveVoting) {
        out.put("gameMode", game.getGameMode().toString());
        out.put("dictatorName", Lobby.DICTATOR_NAME);
        out.put("round", game.getRound());

        out.put("president", game.getCurrentPresident());
        out.put("chancellor", game.getCurrentChancellor());
        out.put("state", game.getState().toString());
        out.put("lastState", game.getLastState().toString());
        out.put("lastPresident", game.getLastPresident());
        out.put("lastChancellor", game.getLastChancellor());
        out.put("targetUser", game.getTarget());

        out.put("electionTracker", game.getElectionTracker());
        out.put("electionTrackerAdvanced", game.didElectionTrackerAdvance());
        out.put("lastPolicy", game.getLastEnactedPolicy().toString().toUpperCase());

        out.put("drawSize", game.getDrawSize());
        out.put("discardSize", game.getDiscardSize());
        out.put("fascistPolicies", game.getNumFascistPolicies());
        out.put("liberalPolicies", game.getNumLiberalPolicies());

        out.put("liberalPoliciesToWin", game.getLiberalPoliciesToWin());
        out.put("fascistPoliciesToWin", game.getFascistPoliciesToWin());
        out.put("minPoliciesForHitlerWin", game.getMinPoliciesForChancellorVictory());
        out.put("vetoUnlockThreshold", game.getVetoUnlockThreshold());
        out.put("hitlerKnowsFascists", game.doesHitlerKnowFascists());
        out.put("canVeto", game.isVetoUnlocked() && !game.didVetoOccurThisTurn());

        out.put("enactedLiberalPolicies", convertPolicyListToCardArray(game.getEnactedLiberalPolicies()));
        out.put("enactedFascistPolicies", convertPolicyListToCardArray(game.getEnactedFascistPolicies()));
        Policy lastCard = game.getLastEnactedPolicyCard();
        out.put("lastPolicyCard", lastCard != null ? policyToJson(lastCard) : JSONObject.NULL);

        String banned = game.getActiveBannedChancellor();
        out.put("bannedChancellor", banned != null ? banned : "");
        String protectedP = game.getProtectedPlayer();
        out.put("protectedPlayer", protectedP != null ? protectedP : "");
        out.put("lastExecutionBlocked", game.wasLastExecutionBlocked());

        CrisisType crisis = game.getActiveCrisis();
        out.put("activeCrisis", crisis.toString());
        Policy leaked = game.getLeakedTopPolicy();
        out.put("leakedTopPolicy", leaked != null ? policyToJson(leaked) : JSONObject.NULL);

        out.put("roundHistory", convertRoundHistory(game.getRoundHistory()));

        out.put("votesSecret", game.isCurrentVoteSecret());
        out.put("lastVoteSecret", game.isLastVoteSecret());
        out.put("hasLastVoteTally", game.hasLastVoteTally());
        out.put("lastVoteYesCount", game.getLastVoteYesCount());
        out.put("lastVoteNoCount", game.getLastVoteNoCount());
        out.put("hasInfiltrator", game.hasInfiltratorRole());
        out.put("infiltratorOathPending", game.getState() == GameState.INFILTRATOR_OATH);
        out.put("infiltratorOathSealed", game.isInfiltratorOathSealed());
        String revName = game.getRevealedInfiltratorName();
        out.put("revealedInfiltratorName", revName != null ? revName : "");
        out.put("revealedInfiltratorAlliance", game.getRevealedInfiltratorAlliance().toString());
        out.put("blueSafeguardActive", game.isBlueSafeguardActive());
        out.put("lastVoteSafeguarded", game.wasLastVoteSafeguarded());
        out.put("openAuditDone", game.isOpenAuditDone());
        out.put("openAuditBlueCount", game.getOpenAuditBlueCount());

        boolean shouldMaskVotes = game.isCurrentVoteSecret()
                || (maskActiveVoting
                && game.getState() == GameState.CHANCELLOR_VOTING
                && crisis != CrisisType.OPEN_BALLOT);

        if (shouldMaskVotes) {
            // Preserve keys so UI knows who has already voted, while hiding Ja/Nein values.
            Map<String, Boolean> maskedVotes = new HashMap<>();
            for (String voter : game.getVotes().keySet()) {
                maskedVotes.put(voter, Boolean.TRUE);
            }
            out.put("userVotes", new JSONObject(maskedVotes));
        } else {
            out.put("userVotes", new JSONObject(game.getVotes()));
        }
        out.put("vetoOccurred", game.didVetoOccurThisTurn());
    }

    public static JSONObject policyToJson(Policy policy) {
        JSONObject obj = new JSONObject();
        obj.put("id", policy.getId());
        obj.put("type", policy.getType().toString());
        obj.put("title", policy.getTitle());
        obj.put("description", policy.getDescription());
        return obj;
    }

    public static JSONArray convertPolicyListToCardArray(List<Policy> list) {
        JSONArray arr = new JSONArray();
        for (Policy p : list) {
            arr.put(policyToJson(p));
        }
        return arr;
    }

    public static JSONArray convertRoundHistory(List<RoundRecord> records) {
        JSONArray arr = new JSONArray();
        for (RoundRecord rec : records) {
            JSONObject obj = new JSONObject();
            obj.put("round", rec.getRound());
            obj.put("president", rec.getPresident() != null ? rec.getPresident() : "");
            obj.put("chancellor", rec.getChancellor() != null ? rec.getChancellor() : "");
            obj.put("enactedPolicy", rec.getEnactedPolicy() != null ? policyToJson(rec.getEnactedPolicy()) : JSONObject.NULL);
            obj.put("byChaos", rec.isByChaos());
            obj.put("votesSecret", rec.isVotesSecret());
            obj.put("yesCount", rec.getYesCount());
            obj.put("noCount", rec.getNoCount());
            obj.put("votes", rec.isVotesSecret() ? new JSONObject() : new JSONObject(rec.getVotes()));
            obj.put("presidentDrawSize", rec.getPresidentDrawSize());
            obj.put("presidentClaim", rec.getPresidentClaim() != null ? rec.getPresidentClaim() : JSONObject.NULL);
            obj.put("chancellorClaim", rec.getChancellorClaim() != null ? rec.getChancellorClaim() : JSONObject.NULL);
            obj.put("contradiction", rec.isContradiction());
            arr.put(obj);
        }
        return arr;
    }

    /**
     * Converts a list of policies into a string array ("FASCIST" / "LIBERAL").
     */
    public static String[] convertPolicyListToStringArray(List<Policy> list) {
        String[] out = new String[list.size()];
        for (int i = 0; i < list.size(); i++) {
            out[i] = list.get(i).getType().toString();
        }
        return out;
    }
}
