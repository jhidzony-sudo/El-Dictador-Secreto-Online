package server.util;

import game.GameState;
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
        return convert(game, userName, null);
    }

    /**
     * Creates a player-specific JSON representation of a {@link SecretHitlerGame},
     * optionally including the server-selected {@code dictatorName}.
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
        Identity role = game.getPlayer(userName).getIdentity();
        boolean showAllRoles = game.hasGameFinished() || role == Identity.FASCIST
                || (role == Identity.HITLER && playerList.size() <= 6);

        for (int i = 0; i < playerList.size(); i++) {
            JSONObject playerObj = new JSONObject();
            Player player = playerList.get(i);

            playerObj.put("alive", player.isAlive());
            if (player.getUsername().equals(userName) || showAllRoles) {
                playerObj.put("id", player.getIdentity().toString());
            }
            playerObj.put("investigated", player.hasBeenInvestigated());

            playerData.put(player.getUsername(), playerObj);
            playerOrder[i] = player.getUsername();
        }

        out.put("players", playerData);
        out.put("playerOrder", new JSONArray(playerOrder));
        putCommonPublicFields(out, game, false);

        if (dictatorName != null) {
            out.put("dictatorName", dictatorName);
        }

        if (game.getState() == GameState.LEGISLATIVE_PRESIDENT
                && userName != null && userName.equals(game.getCurrentPresident())) {
            out.put("presidentChoices", new JSONArray(convertPolicyListToStringArray(game.getPresidentLegislativeChoices())));
        }
        if (game.getState() == GameState.LEGISLATIVE_CHANCELLOR
                && userName != null && userName.equals(game.getCurrentChancellor())) {
            out.put("chancellorChoices", new JSONArray(convertPolicyListToStringArray(game.getChancellorLegislativeChoices())));
        }
        if (game.getState() == GameState.PRESIDENTIAL_POWER_PEEK
                && userName != null && userName.equals(game.getCurrentPresident())) {
            out.put("peek", new JSONArray(convertPolicyListToStringArray(game.getPeek())));
        }

        return out;
    }

    /**
     * Converts the current game in {@code lobby} into a strictly sanitized PUBLIC
     * JSON packet for the Center-of-Table screen.
     *
     * <p>NEVER includes secret player roles ({@code players[x].id}) while the match
     * is in progress, and NEVER includes {@code presidentChoices}, {@code chancellorChoices},
     * or {@code peek}. Reveals {@code players[x].id} ONLY once {@code game.hasGameFinished()}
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

            playerObj.put("alive", player.isAlive());
            playerObj.put("investigated", player.hasBeenInvestigated());
            if (revealRoles) {
                playerObj.put("id", player.getIdentity().toString());
            }

            playerData.put(player.getUsername(), playerObj);
            playerOrder[i] = player.getUsername();
        }

        out.put("players", playerData);
        out.put("playerOrder", new JSONArray(playerOrder));
        putCommonPublicFields(out, game, true);

        out.put("icon", new JSONObject(lobby.getUsernameToIconMap()));
        out.put("isTableView", true);
        if (lobby.getDictatorName() != null) {
            out.put("dictatorName", lobby.getDictatorName());
        }
        out.put("localPlayers", new JSONArray(lobby.getLocalPlayers()));
        out.put("unseenRolePlayers", new JSONArray(lobby.getUnseenRolePlayers()));
        out.put("pendingLocalActions", new JSONObject(lobby.getPendingLocalActions()));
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

        JSONObject out = new JSONObject();
        out.put(SecretHitlerServer.PARAM_PACKET_TYPE, SecretHitlerServer.PACKET_PRIVATE_VIEW);
        out.put("target", playerName);
        out.put("unlockToken", unlockToken);
        out.put("role", game.getPlayer(playerName).getIdentity().toString());
        if (lobby.getDictatorName() != null) {
            out.put("dictatorName", lobby.getDictatorName());
        }
        out.put("needsRoleReveal", lobby.needsRoleReveal(playerName));
        out.put("pendingAction", pendingAction);
        out.put("canVeto", game.getNumFascistPolicies() == 5 && !game.didVetoOccurThisTurn());
        out.put("gameState", playerGameState);
        return out;
    }

    private static void putCommonPublicFields(JSONObject out, SecretHitlerGame game, boolean maskActiveVoting) {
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

        if (maskActiveVoting && game.getState() == GameState.CHANCELLOR_VOTING) {
            // Preserve keys so UI knows who has already voted, while hiding Ja/Nein values until all votes are in.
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
