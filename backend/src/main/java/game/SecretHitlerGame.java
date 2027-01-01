package game;

import game.datastructures.Deck;
import game.datastructures.Identity;
import game.datastructures.Player;
import game.datastructures.Policy;
import game.datastructures.PolicyCatalog;
import game.datastructures.board.Board;
import game.datastructures.board.EpicBoard;
import game.datastructures.board.FiveToSixPlayerBoard;
import game.datastructures.board.NineToTenPlayerBoard;
import game.datastructures.board.SevenToEightPlayerBoard;

import java.io.IOException;
import java.io.Serializable;
import java.util.*;

/**
 * Keeps track of the state of a game of Secret Hitler / El Dictador Secreto,
 * supporting both {@link GameMode#CLASSIC} and {@link GameMode#EPIC}.
 *
 * Secret Hitler is a social deduction game for 5-10 players, originally
 * created by Goat, Wolf {@literal &} Cabbage (c) 2016.
 * Secret Hitler is licensed through Creative Commons.
 */
public class SecretHitlerGame implements Serializable {
    private static final long serialVersionUID = 2L;

    /////////////////// Static Fields
    // <editor-fold desc="Static Fields">

    // Keeps track of the number of fascists that should be in the game for a given
    // number of players. - - - - - 5 6 7 8 9 10
    public static final int[] NUM_FASCISTS_FOR_PLAYERS = { -1, -1, -1, -1, -1, 1, 1, 2, 2, 3, 3 };

    // The number of fascist and liberal policies in a standard (CLASSIC) deck.
    public static final int NUM_FASCIST_POLICIES = 11;
    public static final int NUM_LIBERAL_POLICIES = 6;

    // The number of fascist and liberal policies in an EPIC deck (24 cards).
    public static final int EPIC_NUM_FASCIST_POLICIES = 15;
    public static final int EPIC_NUM_LIBERAL_POLICIES = 9;
    // 5-player EPIC balanced deck (11 Blue / 13 Red = 45.8% Blue).
    public static final int EPIC_5P_NUM_FASCIST_POLICIES = 13;
    public static final int EPIC_5P_NUM_LIBERAL_POLICIES = 11;

    public static final int MIN_PLAYERS = 5;
    public static final int MAX_PLAYERS = 10;

    public static final int MAX_FAILED_ELECTIONS = 3;
    private static final float VOTING_CUTOFF = 0.5000001f;
    private static final int MIN_DRAW_DECK_SIZE = 3;

    public static final int PRESIDENT_DRAW_SIZE = 3;
    public static final int EMERGENCY_PRESIDENT_DRAW_SIZE = 4;
    public static final int CHANCELLOR_DRAW_SIZE = 2;
    public static final int BLUE_AUDIT_SIZE = 2;

    private static final CrisisType[] ACTIVE_CRISIS_POOL = {
            CrisisType.OPEN_BALLOT,
            CrisisType.EMERGENCY_DRAW,
            CrisisType.TERM_AMNESTY,
            CrisisType.PRESS_LEAK
    };

    // </editor-fold>

    /////////////////// Private Fields
    // <editor-fold desc="Private Fields">

    private final GameMode gameMode;
    private List<Player> playerList;
    private Board board;
    private Deck discard;
    private Deck draw;

    private int electionTracker;

    private GameState state;
    private GameState lastState = GameState.SETUP;
    private int round;

    private Random random;

    // The last president and chancellor that were successfully voted into office.
    private String lastPresident;
    private String lastChancellor;
    private Policy.Type lastEnactedPolicy = Policy.Type.FASCIST;

    private String currentPresident;
    private String currentChancellor;

    // Used during a session with the PRESIDENTIAL_POWER_ELECTION power active to
    // remember the next president.
    private String nextPresident;
    // The president that was elected to take power next (due to the
    // PRESIDENTIAL_POWER_ELECTION power being active).
    private String electedPresident;

    // The player that was targeted with the last presidential power.
    private String target;

    // The options available to either the President or the Chancellor during the
    // legislative session
    private List<Policy> legislativePolicies;
    private int currentRoundPresidentDrawSize = PRESIDENT_DRAW_SIZE;

    private boolean didElectionTrackerAdvance = false;
    private boolean didVetoOccurThisTurn = false;

    private HashMap<String, Boolean> voteMap;

    // EPIC power state
    private String pendingBannedChancellor;
    private String activeBannedChancellor;
    private String protectedPlayer;
    private boolean lastExecutionBlocked = false;

    // EPIC crisis state
    private CrisisType pendingCrisis = CrisisType.NONE;
    private CrisisType activeCrisis = CrisisType.NONE;
    private CrisisType lastTriggeredCrisis = CrisisType.NONE;
    private boolean midgameCrisisTriggered = false;

    // Urna Blindada (EPIC secret ballot tally)
    private int lastVoteYesCount = 0;
    private int lastVoteNoCount = 0;
    private boolean lastVoteSecret = false;
    private boolean hasLastVoteTally = false;

    // El Infiltrado (5-player EPIC)
    private boolean infiltratorOathTriggered = false;
    private boolean infiltratorOathSealed = false;
    private GameState stateAfterOath = GameState.POST_LEGISLATIVE;
    private String revealedInfiltratorName = null;
    private Identity revealedInfiltratorAlliance = Identity.UNASSIGNED;

    // Blue balance A+B (5-player EPIC / EPIC)
    private boolean blueSafeguardActive = false;
    private boolean lastVoteSafeguarded = false;
    private boolean openAuditDone = false;
    private int openAuditBlueCount = -1;

    // Libro de Actas (available in both CLASSIC and EPIC)
    private List<RoundRecord> roundHistory;

    // </editor-fold>

    /////////////////// Public Observers
    // <editor-fold desc="Public Observers">

    public GameMode getGameMode() {
        return gameMode != null ? gameMode : GameMode.CLASSIC;
    }

    /**
     * In CLASSIC mode, Hitler knows the other Fascists in 5-6 player games.
     * In EPIC mode, Hitler is always blind regardless of player count.
     */
    public boolean doesHitlerKnowFascists() {
        return getGameMode() == GameMode.CLASSIC && playerList.size() <= 6;
    }

    public GameState getLastState() {
        return lastState;
    }

    public String getTarget() {
        return target;
    }

    public String getCurrentPresident() {
        return currentPresident;
    }

    public String getCurrentChancellor() {
        return currentChancellor;
    }

    public String getLastPresident() {
        return lastPresident;
    }

    public String getLastChancellor() {
        return lastChancellor;
    }

    public Policy.Type getLastEnactedPolicy() {
        return lastEnactedPolicy;
    }

    public Policy getLastEnactedPolicyCard() {
        return board.getLastEnactedPolicyCard();
    }

    public List<Policy> getEnactedLiberalPolicies() {
        return board.getEnactedLiberalPolicies();
    }

    public List<Policy> getEnactedFascistPolicies() {
        return board.getEnactedFascistPolicies();
    }

    public int getLiberalPoliciesToWin() {
        return board.getLiberalPoliciesToWin();
    }

    public int getFascistPoliciesToWin() {
        return board.getFascistPoliciesToWin();
    }

    public int getMinPoliciesForChancellorVictory() {
        return board.getMinPoliciesForChancellorVictory();
    }

    public int getVetoUnlockThreshold() {
        return board.getVetoUnlockThreshold();
    }

    public boolean canFascistsWinByElection() {
        return board.fascistsCanWinByElection();
    }

    public boolean isVetoUnlocked() {
        return board.isVetoUnlocked();
    }

    public int getDrawSize() {
        return draw.getSize();
    }

    public int getDiscardSize() {
        return discard.getSize();
    }

    public int getElectionTracker() {
        return electionTracker;
    }

    public int getNumFascistPolicies() {
        return board.getNumFascistPolicies();
    }

    public int getNumLiberalPolicies() {
        return board.getNumLiberalPolicies();
    }

    public boolean didElectionTrackerAdvance() {
        return didElectionTrackerAdvance;
    }

    public boolean didVetoOccurThisTurn() {
        return didVetoOccurThisTurn;
    }

    public String getActiveBannedChancellor() {
        return activeBannedChancellor;
    }

    public String getPendingBannedChancellor() {
        return pendingBannedChancellor;
    }

    public String getProtectedPlayer() {
        return protectedPlayer;
    }

    public boolean wasLastExecutionBlocked() {
        return lastExecutionBlocked;
    }

    public CrisisType getActiveCrisis() {
        return activeCrisis != null ? activeCrisis : CrisisType.NONE;
    }

    public CrisisType getPendingCrisis() {
        return pendingCrisis != null ? pendingCrisis : CrisisType.NONE;
    }

    /**
     * In EPIC mode, chancellor votes are always secret (Urna Blindada) except during
     * the {@link CrisisType#OPEN_BALLOT} crisis round. CLASSIC mode is always public.
     */
    public boolean isCurrentVoteSecret() {
        return getGameMode() == GameMode.EPIC && getActiveCrisis() != CrisisType.OPEN_BALLOT;
    }

    public boolean isLastVoteSecret() {
        return lastVoteSecret;
    }

    public boolean hasLastVoteTally() {
        return hasLastVoteTally;
    }

    public int getLastVoteYesCount() {
        return lastVoteYesCount;
    }

    public int getLastVoteNoCount() {
        return lastVoteNoCount;
    }

    public boolean hasInfiltratorRole() {
        for (Player p : playerList) {
            if (p.isInfiltrator()) {
                return true;
            }
        }
        return false;
    }

    public boolean isPlayerInfiltrator(String username) {
        if (username == null || !hasPlayer(username)) {
            return false;
        }
        return getPlayer(username).isInfiltrator();
    }

    public Player getInfiltratorPlayer() {
        for (Player p : playerList) {
            if (p.isInfiltrator()) {
                return p;
            }
        }
        return null;
    }

    public boolean isInfiltratorOathTriggered() {
        return infiltratorOathTriggered;
    }

    public boolean isInfiltratorOathSealed() {
        return infiltratorOathSealed;
    }

    public String getRevealedInfiltratorName() {
        return revealedInfiltratorName;
    }

    public Identity getRevealedInfiltratorAlliance() {
        return revealedInfiltratorAlliance != null ? revealedInfiltratorAlliance : Identity.UNASSIGNED;
    }

    public boolean isBlueSafeguardActive() {
        return blueSafeguardActive;
    }

    public boolean wasLastVoteSafeguarded() {
        return lastVoteSafeguarded;
    }

    public boolean isOpenAuditDone() {
        return openAuditDone;
    }

    public int getOpenAuditBlueCount() {
        return openAuditBlueCount;
    }

    /**
     * Computes whether a player won once the game has finished.
     * For {@link Identity#INFILTRATOR}: loses if the game ends before swearing the oath;
     * after swearing, wins with their sworn alliance even if subsequently executed.
     */
    public boolean didPlayerWin(String username) {
        if (!hasGameFinished() || username == null || !hasPlayer(username)) {
            return false;
        }
        Player p = getPlayer(username);
        boolean liberalWon = state == GameState.LIBERAL_VICTORY_POLICY
                || state == GameState.LIBERAL_VICTORY_EXECUTION;
        boolean fascistWon = state == GameState.FASCIST_VICTORY_POLICY
                || state == GameState.FASCIST_VICTORY_ELECTION;

        if (p.isInfiltrator()) {
            if (!p.hasSwornOath()) {
                return false;
            }
            return (p.getSwornAlliance() == Identity.LIBERAL && liberalWon)
                    || (p.getSwornAlliance() == Identity.FASCIST && fascistWon);
        }
        if (p.isFascist()) {
            return fascistWon;
        }
        return liberalWon;
    }

    /**
     * Returns the leaked top policy card of the draw pile while {@link CrisisType#PRESS_LEAK}
     * is active in EPIC mode, or {@code null} otherwise.
     */
    public Policy getLeakedTopPolicy() {
        if (getGameMode() != GameMode.EPIC || getActiveCrisis() != CrisisType.PRESS_LEAK) {
            return null;
        }
        if (draw.isEmpty() && !discard.isEmpty()) {
            shuffleDiscardIntoDraw();
        }
        return draw.isEmpty() ? null : draw.peek(0);
    }

    /**
     * Returns how many discards remain for the President during {@code LEGISLATIVE_PRESIDENT}
     * (normally 1; 2 then 1 during {@link CrisisType#EMERGENCY_DRAW}).
     */
    public int getPresidentDiscardsRemaining() {
        if (state != GameState.LEGISLATIVE_PRESIDENT || legislativePolicies == null) {
            return 0;
        }
        return Math.max(0, legislativePolicies.size() - CHANCELLOR_DRAW_SIZE);
    }

    /**
     * Returns a copy of the chronological Libro de Actas history.
     */
    public List<RoundRecord> getRoundHistory() {
        return new ArrayList<>(roundHistory);
    }

    // </editor-fold>

    /////////////////// Constructors
    // <editor-fold desc="Constructor">

    /**
     * Constructs a new CLASSIC game of Secret Hitler with the given players.
     */
    public SecretHitlerGame(Collection<String> players) {
        this(players, GameMode.CLASSIC);
    }

    /**
     * Constructs a new game of Secret Hitler with the given players and {@link GameMode}.
     */
    public SecretHitlerGame(Collection<String> players, GameMode mode) {
        if (players.size() < MIN_PLAYERS) {
            throw new IllegalArgumentException("There must be at least " + MIN_PLAYERS + " to start the game (only "
                    + players.size() + " provided).");
        } else if (players.size() > MAX_PLAYERS) {
            throw new IllegalArgumentException(
                    "There can be a max of " + MAX_PLAYERS + " in a game (" + players.size() + " provided).");
        }

        this.gameMode = mode != null ? mode : GameMode.CLASSIC;

        // Set up the list of players.
        playerList = new ArrayList<>();
        for (String name : players) {
            playerList.add(new Player(name));
        }

        random = new Random();
        electionTracker = 0;
        voteMap = new HashMap<>();
        roundHistory = new ArrayList<>();
        pendingBannedChancellor = null;
        activeBannedChancellor = null;
        protectedPlayer = null;
        lastExecutionBlocked = false;
        pendingCrisis = CrisisType.NONE;
        activeCrisis = CrisisType.NONE;
        lastTriggeredCrisis = CrisisType.NONE;
        midgameCrisisTriggered = false;
        currentRoundPresidentDrawSize = PRESIDENT_DRAW_SIZE;

        resetDeck();
        assignRoles();
        electionTracker = 0;

        // Assign a new board based on game mode and number of players.
        if (this.gameMode == GameMode.EPIC) {
            board = new EpicBoard();
        } else if (playerList.size() <= 6) {
            board = new FiveToSixPlayerBoard();
        } else if (playerList.size() <= 8) {
            board = new SevenToEightPlayerBoard();
        } else {
            board = new NineToTenPlayerBoard();
        }

        currentPresident = playerList.get(0).getUsername();
        currentChancellor = null;
        lastChancellor = null;
        lastPresident = null;

        state = GameState.CHANCELLOR_NOMINATION;
        round = 1;
    }

    private void readObject(java.io.ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        if (this.random == null) {
            this.random = new Random();
        }
        if (this.roundHistory == null) {
            this.roundHistory = new ArrayList<>();
        }
        if (this.pendingCrisis == null) {
            this.pendingCrisis = CrisisType.NONE;
        }
        if (this.activeCrisis == null) {
            this.activeCrisis = CrisisType.NONE;
        }
        if (this.lastTriggeredCrisis == null) {
            this.lastTriggeredCrisis = CrisisType.NONE;
        }
        if (this.currentRoundPresidentDrawSize <= 0) {
            this.currentRoundPresidentDrawSize = PRESIDENT_DRAW_SIZE;
        }
    }

    // </editor-fold>

    /////////////////// Player Management
    // <editor-fold desc="Player Management">

    /**
     * Checks if the game has a player with the given username.
     */
    public boolean hasPlayer(String username) {
        if (username == null) {
            return false;
        }
        for (Player p : playerList) {
            if (p.getUsername().equals(username)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gets the list of active players.
     */
    public List<Player> getPlayerList() {
        return new ArrayList<>(playerList);
    }

    private int indexOfPlayer(String username) {
        for (int i = 0; i < playerList.size(); i++) {
            if (playerList.get(i).getUsername().equals(username)) {
                return i;
            }
        }
        return -1;
    }

    public Player getPlayer(String username) {
        return playerList.get(indexOfPlayer(username));
    }

    // </editor-fold>

    /////////////////// Game Setup
    // <editor-fold desc="Game Setup">

    /**
     * Resets the Draw and Discard decks using readable Spanish laws from {@link PolicyCatalog}.
     * CLASSIC uses 6 Blue / 11 Red (17 cards); EPIC uses 9 Blue / 15 Red (24 cards).
     */
    private void resetDeck() {
        draw = new Deck();
        discard = new Deck();

        int liberalCount;
        int fascistCount;
        if (getGameMode() == GameMode.EPIC) {
            if (playerList != null && playerList.size() == 5) {
                liberalCount = EPIC_5P_NUM_LIBERAL_POLICIES;
                fascistCount = EPIC_5P_NUM_FASCIST_POLICIES;
            } else {
                liberalCount = EPIC_NUM_LIBERAL_POLICIES;
                fascistCount = EPIC_NUM_FASCIST_POLICIES;
            }
        } else {
            liberalCount = NUM_LIBERAL_POLICIES;
            fascistCount = NUM_FASCIST_POLICIES;
        }

        List<Policy> policies = PolicyCatalog.createDeckPolicies(liberalCount, fascistCount, random);
        for (Policy p : policies) {
            draw.add(p);
        }

        draw.shuffle();
    }

    /**
     * Randomly assigns the player roles.
     */
    private void assignRoles() {
        int players = playerList.size();
        if (players < MIN_PLAYERS) {
            throw new IllegalStateException("Cannot assign roles with insufficient players.");
        } else if (players > MAX_PLAYERS) {
            throw new IllegalStateException("Cannot assign roles with too many players.");
        }

        int numFascistsToSet = NUM_FASCISTS_FOR_PLAYERS[players];

        // Set all players to default state
        for (Player player : playerList) {
            player.setIdentity(Identity.LIBERAL);
        }

        // Randomly set one player to be hitler
        int indexOfHitler = random.nextInt(players);
        playerList.get(indexOfHitler).setIdentity(Identity.HITLER);

        while (numFascistsToSet > 0) {
            int randomIndex = random.nextInt(players);
            if (!playerList.get(randomIndex).isFascist()) {
                playerList.get(randomIndex).setIdentity(Identity.FASCIST);
                numFascistsToSet--;
            }
        }

        // In 5-player EPIC mode, replace the 3rd Democrat with El Infiltrado
        if (getGameMode() == GameMode.EPIC && players == 5) {
            List<Player> liberalCandidates = new ArrayList<>();
            for (Player player : playerList) {
                if (player.getIdentity() == Identity.LIBERAL) {
                    liberalCandidates.add(player);
                }
            }
            if (!liberalCandidates.isEmpty()) {
                Player infiltrator = liberalCandidates.get(random.nextInt(liberalCandidates.size()));
                infiltrator.setIdentity(Identity.INFILTRATOR);
            }
        }
    }

    // </editor-fold>

    /////////////////// State Management
    // <editor-fold desc="State Management">

    /**
     * Gets the current state of the game.
     */
    public GameState getState() {
        if (board != null && !hasGameFinished()) {
            checkIfGameOver();
        }
        return state;
    }

    /**
     * Gets the current round number, starting at 1.
     */
    public int getRound() {
        return round;
    }

    /**
     * Updates the game state if the game ended by policies.
     */
    private void checkIfGameOver() {
        if (board.isFascistVictory()) {
            if (state != GameState.FASCIST_VICTORY_POLICY) {
                this.lastState = this.state;
                state = GameState.FASCIST_VICTORY_POLICY;
            }
        } else if (board.isLiberalVictory()) {
            if (state != GameState.LIBERAL_VICTORY_POLICY) {
                this.lastState = this.state;
                state = GameState.LIBERAL_VICTORY_POLICY;
            }
        }
    }

    /**
     * Returns whether the game has reached an ending victory state.
     */
    public boolean hasGameFinished() {
        return state == GameState.FASCIST_VICTORY_ELECTION
                || state == GameState.FASCIST_VICTORY_POLICY
                || state == GameState.LIBERAL_VICTORY_EXECUTION
                || state == GameState.LIBERAL_VICTORY_POLICY;
    }

    /**
     * Adds the discard deck to the draw deck and shuffles.
     */
    private void shuffleDiscardIntoDraw() {
        while (!discard.isEmpty()) {
            draw.add(discard.remove());
        }
        draw.shuffle();
    }

    /**
     * Schedules a random non-NONE crisis for the upcoming round in EPIC mode,
     * avoiding an immediate repeat of the previous/current crisis.
     */
    private void triggerRandomCrisis() {
        if (getGameMode() != GameMode.EPIC) {
            return;
        }
        List<CrisisType> candidates = new ArrayList<>(ACTIVE_CRISIS_POOL.length);
        for (CrisisType c : ACTIVE_CRISIS_POOL) {
            if (c != lastTriggeredCrisis && c != activeCrisis) {
                candidates.add(c);
            }
        }
        if (candidates.isEmpty()) {
            for (CrisisType c : ACTIVE_CRISIS_POOL) {
                if (c != lastTriggeredCrisis) {
                    candidates.add(c);
                }
            }
        }
        CrisisType chosen = candidates.get(random.nextInt(candidates.size()));
        pendingCrisis = chosen;
        lastTriggeredCrisis = chosen;
    }

    /** Package-private test hook for deterministic verification of each CrisisType. */
    void setActiveCrisisForTest(CrisisType crisis) {
        this.activeCrisis = crisis != null ? crisis : CrisisType.NONE;
        if (this.activeCrisis == CrisisType.PRESS_LEAK && draw.isEmpty() && !discard.isEmpty()) {
            shuffleDiscardIntoDraw();
        }
    }

    /** Package-private test hook for deterministic board/deck setups in unit tests. */
    Board getBoardForTest() {
        return board;
    }

    /** Package-private test hook to inspect/seed draw deck in unit tests. */
    Deck getDrawDeckForTest() {
        return draw;
    }

    /** Package-private test hook to inspect/seed discard deck in unit tests. */
    Deck getDiscardDeckForTest() {
        return discard;
    }

    // </editor-fold>

    /////////////////// Nomination and Voting
    // <editor-fold desc="Nomination and Voting">

    public int getLivingPlayerCount() {
        int numLivingPlayers = 0;
        for (Player player : playerList) {
            if (player.isAlive()) {
                numLivingPlayers++;
            }
        }
        return numLivingPlayers;
    }

    private boolean passesBaseChancellorRules(String username) {
        if (username == null || !hasPlayer(username)) {
            return false;
        }
        if (!getPlayer(username).isAlive()) {
            return false;
        }
        if (username.equals(currentPresident)) {
            return false;
        }
        if (getActiveCrisis() != CrisisType.TERM_AMNESTY) {
            int numLivingPlayers = getLivingPlayerCount();
            if (username.equals(lastChancellor) || (username.equals(lastPresident) && numLivingPlayers > 5)) {
                return false;
            }
        }
        return true;
    }

    /**
     * Returns whether {@code username} is currently eligible to be nominated as Chancellor,
     * honoring term limits (skipped under {@link CrisisType#TERM_AMNESTY}) and
     * {@code activeBannedChancellor} (with deadlock-prevention fallback if no other candidate exists).
     */
    public boolean isEligibleChancellor(String username) {
        if (!passesBaseChancellorRules(username)) {
            return false;
        }
        if (activeBannedChancellor != null && username.equals(activeBannedChancellor)) {
            for (Player p : playerList) {
                String other = p.getUsername();
                if (!other.equals(activeBannedChancellor) && passesBaseChancellorRules(other)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * Returns the list of living players eligible to be nominated as Chancellor right now.
     */
    public List<String> getEligibleChancellors() {
        List<String> eligible = new ArrayList<>();
        for (Player p : playerList) {
            if (isEligibleChancellor(p.getUsername())) {
                eligible.add(p.getUsername());
            }
        }
        return eligible;
    }

    /**
     * Selects the chancellor for the current legislation.
     */
    public void nominateChancellor(String username) {
        int numLivingPlayers = getLivingPlayerCount();

        if (getState() != GameState.CHANCELLOR_NOMINATION) {
            throw new IllegalStateException("Cannot elect a chancellor now (invalid state).");
        } else if (username == null || !hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        } else if (!getPlayer(username).isAlive()) {
            throw new IllegalArgumentException("Player " + username + " is dead and cannot be elected for chancellor.");
        } else if (username.equals(currentPresident)) {
            throw new IllegalArgumentException("President cannot choose themselves as chancellor.");
        } else if (getActiveCrisis() != CrisisType.TERM_AMNESTY
                && (username.equals(lastChancellor) || (username.equals(lastPresident) && numLivingPlayers > 5))) {
            throw new IllegalArgumentException("Cannot elect chancellor that was previously in office.");
        } else if (activeBannedChancellor != null && username.equals(activeBannedChancellor)
                && !isEligibleChancellor(username)) {
            throw new IllegalArgumentException("Player " + username + " is banned from being chancellor this round.");
        }

        didElectionTrackerAdvance = false;
        currentChancellor = username;
        this.lastState = this.state;
        state = GameState.CHANCELLOR_VOTING;
        voteMap = new HashMap<>();
    }

    /**
     * Returns whether the given player has voted yet during the currently open voting round.
     */
    public boolean hasPlayerVoted(String username) {
        return voteMap.containsKey(username);
    }

    /**
     * Registers a vote for chancellor from a given player.
     */
    public void registerVote(String username, boolean vote) {
        if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " is not in the game and cannot vote.");
        } else if (voteMap.containsKey(username)) {
            throw new IllegalStateException("Player " + username + " cannot vote twice.");
        } else if (state != GameState.CHANCELLOR_VOTING) {
            throw new IllegalStateException("Player " + username + " cannot vote when a vote is not taking place.");
        }

        voteMap.put(username, vote);

        // Count up votes and check if all votes have been submitted.
        boolean allPlayersHaveVoted = true;
        int totalVotes = 0;
        int totalYesVotes = 0;

        for (Player player : playerList) {
            String playerName = player.getUsername();

            if (player.isAlive()) {
                if (voteMap.containsKey(playerName)) {
                    totalVotes += 1;
                    if (voteMap.get(playerName)) {
                        totalYesVotes += 1;
                    }
                } else {
                    allPlayersHaveVoted = false;
                }
            }
        }

        if (allPlayersHaveVoted) {
            this.lastVoteYesCount = totalYesVotes;
            this.lastVoteNoCount = totalVotes - totalYesVotes;
            this.lastVoteSecret = isCurrentVoteSecret();
            this.hasLastVoteTally = true;

            if (((float) totalYesVotes / (float) totalVotes) > VOTING_CUTOFF) { // vote passed
                lastChancellor = currentChancellor;
                lastPresident = currentPresident;
                if (getPlayer(currentChancellor).isHitler() && board.fascistsCanWinByElection()) {
                    this.lastState = this.state;
                    state = GameState.FASCIST_VICTORY_ELECTION;
                } else {
                    startLegislativeSession();
                }
            } else { // vote failed
                advanceElectionTracker();
            }
        }
    }

    /**
     * Returns a copy of the vote map for the current/most recent election.
     */
    public Map<String, Boolean> getVotes() {
        return new HashMap<>(voteMap);
    }

    /**
     * Advances the election tracker and enacts a policy by chaos if needed.
     */
    private void advanceElectionTracker() {
        if (blueSafeguardActive) {
            blueSafeguardActive = false;
            lastVoteSafeguarded = true;
            didElectionTrackerAdvance = false;
            concludePresidentialActions();
            return;
        }
        lastVoteSafeguarded = false;
        didElectionTrackerAdvance = true;
        electionTracker += 1;
        if (electionTracker == MAX_FAILED_ELECTIONS) {
            if (draw.getSize() < MIN_DRAW_DECK_SIZE) {
                shuffleDiscardIntoDraw();
            }
            Policy newPolicy = draw.remove();
            board.enactPolicy(newPolicy);
            electionTracker = 0;

            roundHistory.add(new RoundRecord(
                    round,
                    currentPresident,
                    currentChancellor,
                    newPolicy,
                    true,
                    voteMap,
                    PRESIDENT_DRAW_SIZE,
                    isCurrentVoteSecret()));

            onEnactPolicy(newPolicy.getType());
        } else {
            if (getGameMode() == GameMode.EPIC && electionTracker == 2) {
                triggerRandomCrisis();
            }
            concludePresidentialActions();
        }
    }

    // </editor-fold>

    /////////////////// President Management
    // <editor-fold desc="President Management">

    private void concludePresidentialActions() {
        this.lastState = this.state;
        this.state = GameState.POST_LEGISLATIVE;
    }

    /**
     * Called to end the current president's term and start the next round.
     */
    public void endPresidentialTerm() {
        if (this.state != GameState.POST_LEGISLATIVE) {
            throw new IllegalStateException();
        }

        if (electedPresident != null) {
            currentPresident = electedPresident;
            electedPresident = null;
        } else if (nextPresident != null) {
            currentPresident = nextPresident;
            while (!getPlayer(currentPresident).isAlive()) {
                int presIndex = indexOfPlayer(currentPresident);
                List<Player> players = getPlayerList();
                int nextPresIndex = (presIndex + 1) % players.size();
                currentPresident = players.get(nextPresIndex).getUsername();
            }
            nextPresident = null;
        } else {
            currentPresident = getNextActivePlayer(currentPresident);
        }

        // Promote per-round EPIC statuses (ban lasts 1 full round; crisis lasts 1 full round)
        activeBannedChancellor = pendingBannedChancellor;
        pendingBannedChancellor = null;
        lastExecutionBlocked = false;

        if (getGameMode() == GameMode.EPIC) {
            activeCrisis = pendingCrisis != null ? pendingCrisis : CrisisType.NONE;
            pendingCrisis = CrisisType.NONE;
            if (activeCrisis == CrisisType.PRESS_LEAK && draw.isEmpty() && !discard.isEmpty()) {
                shuffleDiscardIntoDraw();
            }
        } else {
            activeCrisis = CrisisType.NONE;
            pendingCrisis = CrisisType.NONE;
        }

        currentChancellor = null;
        this.lastState = this.state;
        this.state = GameState.CHANCELLOR_NOMINATION;
        this.round++;
    }

    private String getNextActivePlayer(String player) {
        for (int i = 1; i < playerList.size(); i++) {
            int index = (i + indexOfPlayer(player)) % playerList.size();
            if (playerList.get(index).isAlive()) {
                return playerList.get(index).getUsername();
            }
        }
        return null;
    }

    // </editor-fold>

    /////////////////// Legislative Session
    // <editor-fold desc="Legislative Session">

    private void startLegislativeSession() {
        if (this.state != this.lastState && this.state != GameState.LEGISLATIVE_PRESIDENT) {
            this.lastState = this.state;
            state = GameState.LEGISLATIVE_PRESIDENT;
        }

        int drawCount = (getGameMode() == GameMode.EPIC && getActiveCrisis() == CrisisType.EMERGENCY_DRAW)
                ? EMERGENCY_PRESIDENT_DRAW_SIZE
                : PRESIDENT_DRAW_SIZE;
        int requiredDeckSize = Math.max(MIN_DRAW_DECK_SIZE, drawCount);
        if (draw.getSize() < requiredDeckSize) {
            shuffleDiscardIntoDraw();
        }

        currentRoundPresidentDrawSize = drawCount;
        legislativePolicies = new ArrayList<>(drawCount);
        for (int i = 0; i < drawCount; i++) {
            legislativePolicies.add(draw.remove());
        }
    }

    /**
     * Gets the legislative choices available for the President.
     */
    public List<Policy> getPresidentLegislativeChoices() {
        if (state != GameState.LEGISLATIVE_PRESIDENT) {
            throw new IllegalStateException(
                    "Cannot get President legislative choices when not in legislative session.");
        }
        return new ArrayList<>(legislativePolicies);
    }

    /**
     * Discards a Policy from the president's hand.
     * During {@link CrisisType#EMERGENCY_DRAW} (4 cards drawn), stays in
     * {@code LEGISLATIVE_PRESIDENT} after the first discard (4 -> 3) and advances
     * to {@code LEGISLATIVE_CHANCELLOR} after the second discard (3 -> 2).
     */
    public void presidentDiscardPolicy(int index) {
        if (state != GameState.LEGISLATIVE_PRESIDENT) {
            throw new IllegalStateException("Cannot discard a policy from the president's hand in this state.");
        } else if (index < 0 || index >= legislativePolicies.size()) {
            throw new IndexOutOfBoundsException("Cannot discard policy at the index " + index + "");
        }
        discard.add(legislativePolicies.remove(index));
        if (legislativePolicies.size() <= CHANCELLOR_DRAW_SIZE) {
            this.lastState = this.state;
            state = GameState.LEGISLATIVE_CHANCELLOR;
        }
    }

    /**
     * Gets the legislative choices available for the Chancellor.
     */
    public List<Policy> getChancellorLegislativeChoices() {
        if (getState() != GameState.LEGISLATIVE_CHANCELLOR && getState() != GameState.LEGISLATIVE_PRESIDENT_VETO) {
            throw new IllegalStateException(
                    "Cannot get Chancellor legislative choices when not in legislative session.");
        }
        if (legislativePolicies.size() != CHANCELLOR_DRAW_SIZE) {
            throw new IllegalStateException(
                    "An incorrect number of legislative policies are available for the chancellor ("
                            + legislativePolicies.size() + " instead of " + CHANCELLOR_DRAW_SIZE);
        }
        return new ArrayList<>(legislativePolicies);
    }

    /**
     * Enacts the Policy at {@code index} in the chancellor's hand and discards the other.
     */
    public void chancellorEnactPolicy(int index) {
        if (getState() != GameState.LEGISLATIVE_CHANCELLOR) {
            throw new IllegalStateException("Cannot discard a policy from the chancellor's hand in this state.");
        } else if (index < 0 || index >= CHANCELLOR_DRAW_SIZE) {
            throw new IndexOutOfBoundsException("Cannot discard policy at the index " + index + "");
        }

        Policy newPolicy = legislativePolicies.remove(index);
        board.enactPolicy(newPolicy);
        discard.add(legislativePolicies.remove(0));
        didVetoOccurThisTurn = false;

        roundHistory.add(new RoundRecord(
                round,
                currentPresident,
                currentChancellor,
                newPolicy,
                false,
                voteMap,
                currentRoundPresidentDrawSize,
                isCurrentVoteSecret()));

        onEnactPolicy(newPolicy.getType());
    }

    /**
     * Marks the chancellor as having vetoed the current policy agenda.
     */
    public void chancellorVeto() {
        if (getState() != GameState.LEGISLATIVE_CHANCELLOR) {
            throw new IllegalStateException("Cannot veto in state " + getState().toString());
        } else if (!board.isVetoUnlocked()) {
            throw new IllegalStateException(
                    "Cannot veto when there are fewer than " + board.getVetoUnlockThreshold()
                            + " fascist policies enacted (currently " + board.getNumFascistPolicies() + ")");
        } else if (didVetoOccurThisTurn()) {
            throw new IllegalStateException("Cannot veto again once veto is denied.");
        }
        didVetoOccurThisTurn = true;
        state = GameState.LEGISLATIVE_PRESIDENT_VETO;
    }

    /**
     * Handles the president's response to an initiated veto.
     */
    public void presidentialVeto(boolean response) {
        if (state != GameState.LEGISLATIVE_PRESIDENT_VETO) {
            throw new IllegalStateException(
                    "Cannot get president veto input during state " + getState().toString() + "");
        }
        if (response) {
            while (!legislativePolicies.isEmpty()) {
                discard.add(legislativePolicies.remove(0));
            }
            advanceElectionTracker();
            didVetoOccurThisTurn = false;
        } else {
            this.lastState = this.state;
            state = GameState.LEGISLATIVE_CHANCELLOR;
        }
    }

    /**
     * Called AFTER a policy has been enacted; updates deck, triggers midgame crisis (EPIC),
     * checks victory, routes to any activated presidential power, and triggers El Infiltrado's
     * Juramento Secreto once 4 authoritarian policies have been enacted (5p EPIC).
     */
    private void onEnactPolicy(Policy.Type policyType) {
        electionTracker = 0;
        lastEnactedPolicy = policyType;

        if (draw.getSize() < MIN_DRAW_DECK_SIZE) {
            shuffleDiscardIntoDraw();
        }

        // Strategy B: Auditoría Abierta upon enacting the 2nd blue policy in EPIC mode
        if (getGameMode() == GameMode.EPIC && !openAuditDone && board.getNumLiberalPolicies() >= 2) {
            if (draw.getSize() < 3 && !discard.isEmpty()) {
                shuffleDiscardIntoDraw();
            }
            int lookCount = Math.min(3, draw.getSize());
            int blueCount = 0;
            for (int i = 0; i < lookCount; i++) {
                if (draw.peek(i).getType() == Policy.Type.LIBERAL) {
                    blueCount++;
                }
            }
            openAuditDone = true;
            openAuditBlueCount = blueCount;
        }

        if (getGameMode() == GameMode.EPIC && !midgameCrisisTriggered) {
            int totalEnacted = board.getNumLiberalPolicies() + board.getNumFascistPolicies();
            if (totalEnacted >= 4) {
                midgameCrisisTriggered = true;
                triggerRandomCrisis();
            }
        }

        if (board.isFascistVictory() || board.isLiberalVictory()) {
            checkIfGameOver();
            return;
        }

        if (didElectionTrackerAdvance()) {
            this.lastState = this.state;
            lastChancellor = null;
            lastPresident = null;
            if (board.getNumFascistPolicies() >= 4 && maybeTriggerInfiltratorOath(GameState.POST_LEGISLATIVE)) {
                return;
            }
            state = GameState.POST_LEGISLATIVE;
            return;
        }

        GameState nextState;
        switch (board.getActivatedPower()) {
            case PEEK:
                nextState = GameState.PRESIDENTIAL_POWER_PEEK;
                break;
            case EXECUTION:
                nextState = GameState.PRESIDENTIAL_POWER_EXECUTION;
                break;
            case ELECTION:
                nextState = GameState.PRESIDENTIAL_POWER_ELECTION;
                break;
            case INVESTIGATE:
                nextState = GameState.PRESIDENTIAL_POWER_INVESTIGATE;
                break;
            case BAN_CHANCELLOR:
                nextState = GameState.PRESIDENTIAL_POWER_BAN_CHANCELLOR;
                break;
            case BLUE_AUDIT:
                nextState = GameState.PRESIDENTIAL_POWER_BLUE_AUDIT;
                break;
            case BLUE_IMMUNITY:
                nextState = GameState.PRESIDENTIAL_POWER_BLUE_IMMUNITY;
                break;
            case NONE:
            default:
                nextState = GameState.POST_LEGISLATIVE;
                break;
        }

        this.lastState = this.state;
        if (board.getNumFascistPolicies() >= 4 && maybeTriggerInfiltratorOath(nextState)) {
            return;
        }
        state = nextState;
    }

    /**
     * Triggers the one-time private Juramento Secreto phase in 5-player EPIC mode if
     * El Infiltrado exists, is still alive, and has not yet sworn allegiance.
     */
    private boolean maybeTriggerInfiltratorOath(GameState nextStateAfterOath) {
        if (getGameMode() != GameMode.EPIC || playerList.size() != 5 || infiltratorOathTriggered) {
            return false;
        }
        Player infiltrator = getInfiltratorPlayer();
        if (infiltrator == null || !infiltrator.isAlive() || infiltrator.hasSwornOath()) {
            return false;
        }
        infiltratorOathTriggered = true;
        stateAfterOath = nextStateAfterOath != null ? nextStateAfterOath : GameState.POST_LEGISLATIVE;
        this.lastState = this.state;
        state = GameState.INFILTRATOR_OATH;
        return true;
    }

    /**
     * Records El Infiltrado's irreversible private allegiance choice and resumes the game.
     */
    public void swearInfiltratorOath(String playerName, Identity alliance) {
        if (state != GameState.INFILTRATOR_OATH) {
            throw new IllegalStateException("No hay un Juramento Secreto activo en este momento.");
        }
        if (playerName == null || !hasPlayer(playerName)) {
            throw new IllegalArgumentException("El jugador '" + playerName + "' no pertenece a la partida.");
        }
        Player player = getPlayer(playerName);
        if (!player.isInfiltrator()) {
            throw new IllegalStateException("Solo El Infiltrado puede realizar el Juramento Secreto.");
        }
        if (!player.isAlive()) {
            throw new IllegalStateException("Un jugador eliminado no puede realizar el Juramento Secreto.");
        }
        player.setSwornAlliance(alliance);
        infiltratorOathSealed = true;
        revealedInfiltratorName = playerName;
        revealedInfiltratorAlliance = alliance;

        // Strategy A: dynamic balance compensation based on public reveal
        if (alliance == Identity.FASCIST) {
            // Blues are now 2 vs 3 -> add +2 blue laws to draw deck & grant 1 Salvaguarda Democrática
            List<Policy> extraBlues = PolicyCatalog.createDeckPolicies(2, 0, random);
            for (Policy p : extraBlues) {
                draw.add(p);
            }
            draw.shuffle();
            blueSafeguardActive = true;
        } else if (alliance == Identity.LIBERAL) {
            // Infiltrator is publicly exposed as Blue -> protect them with Escudo Constitucional (if none active)
            if (protectedPlayer == null) {
                protectedPlayer = playerName;
            }
        }

        this.lastState = this.state;
        this.state = stateAfterOath != null ? stateAfterOath : GameState.POST_LEGISLATIVE;
    }

    // </editor-fold>

    /////////////////// Libro de Actas Declarations
    // <editor-fold desc="Declarations">

    /**
     * Returns whether {@code username} may submit a Libro de Actas declaration right now.
     * True in {@code POST_LEGISLATIVE} for the current President or Chancellor if the latest
     * record belongs to this round, was not enacted by chaos, and they have not declared yet.
     */
    public boolean canPlayerDeclare(String username) {
        if (username == null || state != GameState.POST_LEGISLATIVE || roundHistory.isEmpty()) {
            return false;
        }
        RoundRecord latest = roundHistory.get(roundHistory.size() - 1);
        if (latest.isByChaos() || latest.getRound() != this.round) {
            return false;
        }
        if (username.equals(latest.getPresident())) {
            return latest.getPresidentClaim() == null;
        }
        if (username.equals(latest.getChancellor())) {
            return latest.getChancellorClaim() == null;
        }
        return false;
    }

    /**
     * Returns whether either the President or Chancellor can still submit a declaration
     * in the current {@code POST_LEGISLATIVE} phase.
     */
    public boolean hasAnyPendingDeclaration() {
        if (state != GameState.POST_LEGISLATIVE || roundHistory.isEmpty()) {
            return false;
        }
        RoundRecord latest = roundHistory.get(roundHistory.size() - 1);
        if (latest.isByChaos() || latest.getRound() != this.round) {
            return false;
        }
        return latest.getPresidentClaim() == null || latest.getChancellorClaim() == null;
    }

    /**
     * Records a hand declaration from the President or Chancellor for the latest non-chaos
     * legislative enactment and automatically computes contradiction detection.
     */
    public void registerDeclaration(String playerName, String claim) {
        if (playerName == null || !hasPlayer(playerName)) {
            throw new IllegalArgumentException("El jugador '" + playerName + "' no pertenece a la partida.");
        }
        if (roundHistory.isEmpty()) {
            throw new IllegalStateException("Aún no hay leyes promulgadas para declarar.");
        }
        boolean allowedState = state == GameState.POST_LEGISLATIVE
                || state == GameState.PRESIDENTIAL_POWER_PEEK
                || state == GameState.PRESIDENTIAL_POWER_INVESTIGATE
                || state == GameState.PRESIDENTIAL_POWER_EXECUTION
                || state == GameState.PRESIDENTIAL_POWER_ELECTION
                || state == GameState.PRESIDENTIAL_POWER_BAN_CHANCELLOR
                || state == GameState.PRESIDENTIAL_POWER_BLUE_AUDIT
                || state == GameState.PRESIDENTIAL_POWER_BLUE_IMMUNITY;
        if (!allowedState) {
            throw new IllegalStateException("No se puede declarar cartas en el estado " + state + ".");
        }

        RoundRecord latest = roundHistory.get(roundHistory.size() - 1);
        if (latest.isByChaos() || latest.getRound() != this.round) {
            throw new IllegalStateException("No hay una promulgación gubernamental activa para declarar en esta ronda.");
        }

        int[] counts = RoundRecord.parseClaimCounts(claim);
        int totalCards = counts[0] + counts[1];
        String normalizedClaim = RoundRecord.formatClaim(counts[0], counts[1]);

        if (playerName.equals(latest.getPresident())) {
            if (latest.getPresidentClaim() != null) {
                throw new IllegalStateException("El presidente ya registró su declaración en esta ronda.");
            }
            if (totalCards != latest.getPresidentDrawSize()) {
                throw new IllegalArgumentException("El presidente debe declarar exactamente "
                        + latest.getPresidentDrawSize() + " cartas.");
            }
            latest.setPresidentClaim(normalizedClaim);
        } else if (playerName.equals(latest.getChancellor())) {
            if (latest.getChancellorClaim() != null) {
                throw new IllegalStateException("El canciller ya registró su declaración en esta ronda.");
            }
            if (totalCards != CHANCELLOR_DRAW_SIZE) {
                throw new IllegalArgumentException("El canciller debe declarar exactamente "
                        + CHANCELLOR_DRAW_SIZE + " cartas.");
            }
            latest.setChancellorClaim(normalizedClaim);
        } else {
            throw new IllegalArgumentException("Solo el presidente o el canciller de esta ronda pueden declarar.");
        }
    }

    // </editor-fold>

    /////////////////// Presidential Powers
    // <editor-fold desc="Presidential Powers">

    /**
     * Gets the preview of the top 3 cards of the deck during {@code PRESIDENTIAL_POWER_PEEK}.
     */
    public List<Policy> getPeek() {
        if (state != GameState.PRESIDENTIAL_POWER_PEEK) {
            throw new IllegalStateException("Cannot peek when the power is not active.");
        }
        if (draw.getSize() < 3 && !discard.isEmpty()) {
            shuffleDiscardIntoDraw();
        }
        if (draw.getSize() < 3) {
            throw new IllegalStateException("Insufficient cards in the draw deck.");
        }
        List<Policy> policies = new ArrayList<>();
        policies.add(draw.peek(0));
        policies.add(draw.peek(1));
        policies.add(draw.peek(2));
        return policies;
    }

    /**
     * Ends the {@code PRESIDENTIAL_POWER_PEEK} state.
     */
    public void endPeek() {
        if (state != GameState.PRESIDENTIAL_POWER_PEEK) {
            throw new IllegalStateException("Cannot end peek when the power is not active.");
        }
        concludePresidentialActions();
    }

    /**
     * Investigates the party identity of a given player.
     */
    public Identity investigatePlayer(String username) {
        if (state != GameState.PRESIDENTIAL_POWER_INVESTIGATE) {
            throw new IllegalStateException("Cannot investigate a player when the power is not active.");
        } else if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        } else if (!getPlayer(username).isAlive()) {
            throw new IllegalArgumentException("Cannot investigate a dead player (" + username + ").");
        } else if (getPlayer(username).hasBeenInvestigated()) {
            throw new IllegalArgumentException("Cannot investigate a player twice (" + username + ").");
        }

        target = username;
        getPlayer(username).investigate();
        concludePresidentialActions();

        if (getPlayer(username).isFascist()) {
            return Identity.FASCIST;
        } else {
            return Identity.LIBERAL;
        }
    }

    /**
     * Executes a given player, unless they are shielded by {@code BLUE_IMMUNITY}.
     */
    public void executePlayer(String username) {
        if (state != GameState.PRESIDENTIAL_POWER_EXECUTION) {
            throw new IllegalStateException("Cannot execute a player when the power is not active.");
        } else if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        }

        Player playerToKill = getPlayer(username);
        if (!playerToKill.isAlive()) {
            throw new IllegalArgumentException("Cannot execute " + username + " because they are not alive.");
        }

        target = username;
        if (username.equals(protectedPlayer)) {
            protectedPlayer = null;
            lastExecutionBlocked = true;
            concludePresidentialActions();
            return;
        }

        lastExecutionBlocked = false;
        playerToKill.kill();
        if (playerToKill.isHitler()) {
            this.lastState = this.state;
            state = GameState.LIBERAL_VICTORY_EXECUTION;
        } else {
            if (!maybeTriggerInfiltratorOath(GameState.POST_LEGISLATIVE)) {
                concludePresidentialActions();
            }
        }
    }

    /**
     * Sets the next president through the Special Election power.
     */
    public void electNextPresident(String username) {
        if (state != GameState.PRESIDENTIAL_POWER_ELECTION) {
            throw new IllegalStateException("Cannot elect a player president when the power is not active.");
        } else if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        } else if (!getPlayer(username).isAlive()) {
            throw new IllegalArgumentException("Cannot elect " + username + " because they are not alive.");
        } else if (this.currentPresident.equals(username)) {
            throw new IllegalArgumentException("President cannot elect themselves during a special election.");
        }

        target = username;
        nextPresident = getNextActivePlayer(currentPresident);
        electedPresident = username;
        concludePresidentialActions();
    }

    /**
     * Bans a living player from being nominated as Chancellor during the entire next round.
     */
    public void banChancellor(String username) {
        if (state != GameState.PRESIDENTIAL_POWER_BAN_CHANCELLOR) {
            throw new IllegalStateException("Cannot ban a chancellor when the power is not active.");
        } else if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        } else if (!getPlayer(username).isAlive()) {
            throw new IllegalArgumentException("Cannot ban " + username + " because they are not alive.");
        } else if (this.currentPresident.equals(username)) {
            throw new IllegalArgumentException("President cannot ban themselves.");
        }

        target = username;
        pendingBannedChancellor = username;
        concludePresidentialActions();
    }

    /**
     * Returns the top 2 cards of the draw pile during {@code PRESIDENTIAL_POWER_BLUE_AUDIT}.
     * Reshuffles discard into draw first if fewer than 3 cards remain in draw.
     */
    public List<Policy> getBlueAuditCards() {
        if (state != GameState.PRESIDENTIAL_POWER_BLUE_AUDIT) {
            throw new IllegalStateException("Cannot audit deck when the power is not active.");
        }
        if (draw.getSize() < MIN_DRAW_DECK_SIZE && !discard.isEmpty()) {
            shuffleDiscardIntoDraw();
        }
        if (draw.getSize() < BLUE_AUDIT_SIZE) {
            throw new IllegalStateException("Insufficient cards in the draw deck for blue audit.");
        }
        List<Policy> cards = new ArrayList<>(BLUE_AUDIT_SIZE);
        cards.add(draw.peek(0));
        cards.add(draw.peek(1));
        return cards;
    }

    /**
     * Resolves {@code PRESIDENTIAL_POWER_BLUE_AUDIT}:
     * {@code 0} or {@code 1} removes that card from the top 2 of draw into discard;
     * {@code -1} keeps both cards on top in their current order.
     */
    public void resolveBlueAudit(int discardIndex) {
        if (state != GameState.PRESIDENTIAL_POWER_BLUE_AUDIT) {
            throw new IllegalStateException("Cannot resolve blue audit when the power is not active.");
        }
        if (draw.getSize() < MIN_DRAW_DECK_SIZE && !discard.isEmpty()) {
            shuffleDiscardIntoDraw();
        }
        if (draw.getSize() < BLUE_AUDIT_SIZE) {
            throw new IllegalStateException("Insufficient cards in the draw deck for blue audit.");
        }
        if (discardIndex < -1 || discardIndex >= BLUE_AUDIT_SIZE) {
            throw new IllegalArgumentException("Invalid blue audit choice: " + discardIndex + " (expected -1, 0, or 1).");
        }

        if (discardIndex == 0) {
            discard.add(draw.remove());
        } else if (discardIndex == 1) {
            Policy top = draw.remove();
            Policy second = draw.remove();
            discard.add(second);
            draw.add(top);
        }
        concludePresidentialActions();
    }

    /**
     * Grants Constitutional Shield immunity to any living player (including self),
     * blocking the next execution targeting that player.
     */
    public void grantImmunity(String username) {
        if (state != GameState.PRESIDENTIAL_POWER_BLUE_IMMUNITY) {
            throw new IllegalStateException("Cannot grant immunity when the power is not active.");
        } else if (!hasPlayer(username)) {
            throw new IllegalArgumentException("Player " + username + " does not exist.");
        } else if (!getPlayer(username).isAlive()) {
            throw new IllegalArgumentException("Cannot grant immunity to a dead player (" + username + ").");
        }

        target = username;
        protectedPlayer = username;
        concludePresidentialActions();
    }

    // </editor-fold>
}
