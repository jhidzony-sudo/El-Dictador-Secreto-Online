/**
 * Copyright 2023, Peyton Lee (@ShrimpCryptid)
 */

package game;

import java.io.IOException;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

import game.datastructures.Identity;
import game.datastructures.Player;
import game.datastructures.Policy;

public class CpuPlayer implements Serializable, Comparable<CpuPlayer> {
  private static final long serialVersionUID = 2L;

  private static final int MAX_REPUTATION = 5;

  private List<Policy.Type> chancellorChoices;
  private List<Policy.Type> lastPresidentDrawnPolicies;
  private int lastPresidentDrawnRound = -1;
  private List<Policy.Type> lastChancellorReceivedPolicies;
  private int lastChancellorReceivedRound = -1;
  private int lastPostLegYieldRound = -1;

  private transient Random random;
  private int lastUpdatedRound = 1;

  /**
   * Tracks the current level of reputation in a range from [-5, 5]
   * for each other player (both other CPUs and players) in the game, starting
   * at neutral (0). The lower the reputation value is, the more
   * likely the CpuPlayer will act as though the player is Fascist/Hitler.
   */
  public final HashMap<String, Integer> playerReputation;

  /**
   * A map of player names to known roles. This is modified at the beginning of
   * the game, and by the Investigate presidential power.
   */
  public final HashMap<String, Identity> knownPlayerRoles;

  /** The name of this CpuPlayer. */
  public final String myName;
  public Player myPlayerData;

  public CpuPlayer(String name) {
    this.myName = name;
    playerReputation = new HashMap<>();
    knownPlayerRoles = new HashMap<>();
    random = new Random();
  }

  public void initialize(SecretHitlerGame game) {
    List<Player> playerList = game.getPlayerList();

    playerReputation.clear();
    for (Player player : playerList) {
      playerReputation.put(player.getUsername(), 0);
    }

    myPlayerData = null;
    for (Player playerData : playerList) {
      if (playerData.getUsername().equals(myName)) {
        myPlayerData = playerData;
        break;
      }
    }
    if (myPlayerData == null) {
      throw new IllegalStateException(
          "Could not find a matching Player username in the current game while initializing this CpuPlayer.");
    }

    myPlayerData.markAsCpu();
    lastUpdatedRound = 1;
    lastPresidentDrawnRound = -1;
    lastChancellorReceivedRound = -1;
    lastPostLegYieldRound = -1;
    lastPresidentDrawnPolicies = null;
    lastChancellorReceivedPolicies = null;
    chancellorChoices = null;

    // Update known identities, honoring CLASSIC vs EPIC blind-Hitler rule
    knownPlayerRoles.clear();
    if (myPlayerData.getIdentity() == Identity.FASCIST ||
        (myPlayerData.getIdentity() == Identity.HITLER && game.doesHitlerKnowFascists())) {
      for (Player player : playerList) {
        if (!player.getUsername().equals(myName)) {
          Identity seen = player.isInfiltrator() ? Identity.LIBERAL : player.getIdentity();
          knownPlayerRoles.put(player.getUsername(), seen);
        }
      }
    }

    knownPlayerRoles.put(myName, myPlayerData.getIdentity());
  }

  private void updateReputation(String name, int repModifier) {
    Integer current = playerReputation.get(name);
    if (current == null) {
      return;
    }
    int newRep = current + repModifier;
    newRep = Math.max(newRep, -MAX_REPUTATION);
    newRep = Math.min(newRep, MAX_REPUTATION);
    playerReputation.put(name, newRep);
  }

  /**
   * Allows the CpuPlayer to update assumptions after legislation is passed.
   */
  public void update(SecretHitlerGame game) {
    String revInf = game.getRevealedInfiltratorName();
    if (revInf != null && !revInf.isEmpty() && !revInf.equals(myName)) {
      Identity revAlliance = game.getRevealedInfiltratorAlliance();
      if (revAlliance == Identity.LIBERAL || revAlliance == Identity.FASCIST) {
        knownPlayerRoles.put(revInf, revAlliance);
      }
    }

    if (game.getRound() > lastUpdatedRound && game.getState() == GameState.POST_LEGISLATIVE) {
      Policy.Type lastPolicy = game.getLastEnactedPolicy();

      if (lastPolicy == null || game.didElectionTrackerAdvance()) {
        return;
      }

      String lastPresident = game.getCurrentPresident();
      String lastChancellor = game.getCurrentChancellor();

      if (myName.equals(lastPresident)) {
        if (chancellorChoices != null && chancellorChoices.size() == 2
            && chancellorChoices.get(0) != chancellorChoices.get(1)) {
          if (game.getLastEnactedPolicy() == Policy.Type.FASCIST) {
            updateReputation(lastChancellor, -3);
          } else {
            updateReputation(lastChancellor, 3);
          }
        }
      } else if (myName.equals(lastChancellor)) {
        // Chancellor already knows what they received.
      } else {
        int repModifier = lastPolicy == Policy.Type.LIBERAL ? 1 : -1;
        if (lastPresident == null || lastChancellor == null) {
          return;
        }
        updateReputation(lastPresident, repModifier);
        updateReputation(lastChancellor, repModifier);
      }

      lastUpdatedRound = game.getRound();
    }
  }

  /**
   * Allows CpuPlayers to take an action, potentially updating the game state.
   *
   * @return Returns true if the CPU took an action that updated the game state.
   */
  public boolean act(SecretHitlerGame game) {
    if (!myPlayerData.isAlive()) {
      return false;
    }

    switch (game.getState()) {
      case CHANCELLOR_NOMINATION:
        return handleChancellorNomination(game);
      case CHANCELLOR_VOTING:
        return handleChancellorVoting(game);
      case LEGISLATIVE_PRESIDENT:
        return handleLegislativePresident(game);
      case LEGISLATIVE_CHANCELLOR:
        return handleLegislativeChancellor(game);
      case LEGISLATIVE_PRESIDENT_VETO:
        return handlePresidentVeto(game);
      case PRESIDENTIAL_POWER_PEEK:
        return handlePresidentialPowerPeek(game);
      case PRESIDENTIAL_POWER_INVESTIGATE:
        return handlePresidentialPowerInvestigate(game);
      case PRESIDENTIAL_POWER_EXECUTION:
        return handlePresidentialPowerExecution(game);
      case PRESIDENTIAL_POWER_ELECTION:
        return handlePresidentialPowerElection(game);
      case PRESIDENTIAL_POWER_BAN_CHANCELLOR:
        return handlePresidentialPowerBanChancellor(game);
      case PRESIDENTIAL_POWER_BLUE_AUDIT:
        return handlePresidentialPowerBlueAudit(game);
      case PRESIDENTIAL_POWER_BLUE_IMMUNITY:
        return handlePresidentialPowerBlueImmunity(game);
      case INFILTRATOR_OATH:
        return handleInfiltratorOath(game);
      case POST_LEGISLATIVE:
        return handlePostLegislative(game);
      default:
        return false;
    }
  }

  private Identity getEffectiveIdentity() {
    if (myPlayerData.isInfiltrator()) {
      return myPlayerData.hasSwornOath() ? myPlayerData.getSwornAlliance() : Identity.LIBERAL;
    }
    return myPlayerData.getIdentity();
  }

  private boolean handleInfiltratorOath(SecretHitlerGame game) {
    if (!myPlayerData.isInfiltrator() || myPlayerData.hasSwornOath()) {
      return false;
    }
    if (random == null) {
      random = new Random();
    }
    // Tactical heuristic: lean slightly toward the team closer to victory, with uncertainty
    double blueProgress = (double) game.getNumLiberalPolicies() / Math.max(1, game.getLiberalPoliciesToWin());
    double redProgress = (double) game.getNumFascistPolicies() / Math.max(1, game.getFascistPoliciesToWin());
    double probLiberal = 0.5 + 0.4 * (blueProgress - redProgress);
    probLiberal = Math.max(0.2, Math.min(0.8, probLiberal));
    Identity chosen = random.nextDouble() < probLiberal ? Identity.LIBERAL : Identity.FASCIST;
    game.swearInfiltratorOath(myName, chosen);
    knownPlayerRoles.put(myName, chosen);
    return true;
  }

  private boolean isFascistInDanger(SecretHitlerGame game) {
    return game.getNumLiberalPolicies() >= game.getLiberalPoliciesToWin() - 1;
  }

  private boolean isLiberalInDanger(SecretHitlerGame game) {
    return game.getNumFascistPolicies() >= game.getFascistPoliciesToWin() - 1;
  }

  private boolean canHitlerWinByElection(SecretHitlerGame game) {
    return game.canFascistsWinByElection();
  }

  private List<Player> removeDeadPlayersAndSelf(List<Player> playerList) {
    List<Player> ret = new ArrayList<Player>(playerList);
    Iterator<Player> itr = ret.iterator();
    while (itr.hasNext()) {
      Player curr = itr.next();
      if (curr.getUsername().equals(myName) || !curr.isAlive()) {
        itr.remove();
      }
    }
    return ret;
  }

  private boolean handleChancellorNomination(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }

    // Filter using exact game eligibility (respects TERM_AMNESTY, activeBannedChancellor, and fallback)
    List<Player> eligiblePlayers = new ArrayList<>();
    for (Player p : game.getPlayerList()) {
      if (game.isEligibleChancellor(p.getUsername())) {
        eligiblePlayers.add(p);
      }
    }

    String chancellorName;
    if (getEffectiveIdentity() == Identity.FASCIST) {
      if (canHitlerWinByElection(game)) {
        chancellorName = chooseRandomPlayerWeighted(eligiblePlayers, 0.35f, 1.5f, 0.15f, 0.05f);
      } else {
        chancellorName = chooseRandomPlayerWeighted(eligiblePlayers, 1f, 0.25f, 0.5f, 0.25f);
      }
    } else if (getEffectiveIdentity() == Identity.HITLER) {
      chancellorName = chooseRandomPlayerWeighted(eligiblePlayers, 0.5f, 0, 1, 0.25f);
    } else {
      if (canHitlerWinByElection(game)) {
        chancellorName = chooseRandomPlayerWeighted(eligiblePlayers, 0.01f, 0, 1, 0.05f);
      } else {
        chancellorName = chooseRandomPlayerWeighted(eligiblePlayers, 0.01f, 0, 1, 0.1f);
      }
    }

    game.nominateChancellor(chancellorName);
    return true;
  }

  private void voteWithProbability(SecretHitlerGame game, float yesProbability) {
    double t = random.nextDouble();
    boolean vote = t <= yesProbability;
    game.registerVote(myName, vote);
  }

  private int getPlayerReputationWithIdentity(String playerName) {
    int reputation = playerReputation.getOrDefault(playerName, 0);
    if (knownPlayerRoles.containsKey(playerName)) {
      Identity id = knownPlayerRoles.get(playerName);
      if (id == Identity.FASCIST || id == Identity.HITLER) {
        reputation = -1 * MAX_REPUTATION;
      } else {
        reputation = MAX_REPUTATION;
      }
    }
    return reputation;
  }

  private boolean handleChancellorVoting(SecretHitlerGame game) {
    if (game.hasPlayerVoted(myName)) {
      return false;
    }

    Identity myId = getEffectiveIdentity();
    String chancellor = game.getCurrentChancellor();
    String president = game.getCurrentPresident();
    int presidentRep = getPlayerReputationWithIdentity(president);
    int chancellorRep = getPlayerReputationWithIdentity(chancellor);

    if (myId == Identity.HITLER) {
      if (myName.equals(president)) {
        presidentRep = MAX_REPUTATION;
      } else if (myName.equals(chancellor)) {
        chancellorRep = MAX_REPUTATION;
      }
    }

    int combinedRep = presidentRep + chancellorRep;
    float t = (combinedRep + 2 * MAX_REPUTATION) / (4f * MAX_REPUTATION);

    // Fascists (and Hitler for themselves) vote YES when electing Hitler wins immediately
    if (myPlayerData.isFascist() && canHitlerWinByElection(game)
        && game.getPlayer(chancellor).isHitler()
        && (myId == Identity.FASCIST || myName.equals(chancellor))) {
      voteWithProbability(game, 0.99f);
      return true;
    }

    if (myId == Identity.FASCIST || (myId == Identity.HITLER && isFascistInDanger(game))) {
      float fascistVoteProbability = 0.8f;
      float liberalVoteProbability = 0.6f;

      if (isFascistInDanger(game)) {
        fascistVoteProbability = 0.9f;
        liberalVoteProbability = 0.25f;
      }
      float voteProbability = t * liberalVoteProbability + (1f - t) * fascistVoteProbability;
      voteWithProbability(game, voteProbability);
      return true;
    }

    int minIndividualRep = -3;
    int minCombinedRep = -2;

    if (canHitlerWinByElection(game)) {
      minIndividualRep = -2;
      minCombinedRep = -1;
    }

    if (presidentRep < minIndividualRep || chancellorRep < minIndividualRep || combinedRep < minCombinedRep) {
      voteWithProbability(game, 0.05f);
    } else {
      float voteProbability = 2f * t - (t * t);
      voteWithProbability(game, voteProbability);
    }
    return true;
  }

  private int tryGetIndexOfPolicy(List<Policy> policies, Policy.Type type) {
    for (int i = 0; i < policies.size(); i++) {
      Policy policy = policies.get(i);
      if (policy.getType() == type) {
        return i;
      }
    }
    return -1;
  }

  private boolean handleLegislativePresident(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }

    List<Policy> policies = game.getPresidentLegislativeChoices();
    int handSize = policies.size();

    // Capture full initial draw for Libro de Actas declarations (works for 3 or 4 cards in EMERGENCY_DRAW)
    if (lastPresidentDrawnRound != game.getRound()) {
      lastPresidentDrawnPolicies = new ArrayList<>(handSize);
      for (Policy p : policies) {
        lastPresidentDrawnPolicies.add(p.getType());
      }
      lastPresidentDrawnRound = game.getRound();
    }

    int fascistPolicyCount = 0;
    for (Policy policy : policies) {
      if (policy.getType() == Policy.Type.FASCIST) {
        fascistPolicyCount++;
      }
    }
    int liberalPolicyCount = handSize - fascistPolicyCount;

    int policyIndexToRemove = 0;
    Identity myId = getEffectiveIdentity();

    if (fascistPolicyCount == handSize || liberalPolicyCount == handSize) {
      policyIndexToRemove = 0;
    } else if (myId == Identity.FASCIST) {
      policyIndexToRemove = tryGetIndexOfPolicy(policies, Policy.Type.LIBERAL);
    } else if (myId == Identity.HITLER) {
      if (isFascistInDanger(game)) {
        policyIndexToRemove = tryGetIndexOfPolicy(policies, Policy.Type.LIBERAL);
      } else {
        policyIndexToRemove = random.nextInt(handSize);
      }
    } else {
      // Liberal
      if (isLiberalInDanger(game) || fascistPolicyCount >= liberalPolicyCount) {
        policyIndexToRemove = tryGetIndexOfPolicy(policies, Policy.Type.FASCIST);
      } else {
        policyIndexToRemove = random.nextInt(handSize);
      }
    }

    if (policyIndexToRemove < 0 || policyIndexToRemove >= handSize) {
      policyIndexToRemove = 0;
    }

    // Only track the final 2 cards handed to Chancellor
    if (handSize - 1 == SecretHitlerGame.CHANCELLOR_DRAW_SIZE) {
      chancellorChoices = new ArrayList<>(SecretHitlerGame.CHANCELLOR_DRAW_SIZE);
      for (Policy policy : policies) {
        chancellorChoices.add(policy.getType());
      }
      chancellorChoices.remove(policyIndexToRemove);
    }

    game.presidentDiscardPolicy(policyIndexToRemove);
    return true;
  }

  private boolean handleLegislativeChancellor(SecretHitlerGame game) {
    if (!myName.equals(game.getCurrentChancellor())) {
      return false;
    }

    Identity myId = getEffectiveIdentity();
    List<Policy> policies = game.getChancellorLegislativeChoices();

    if (lastChancellorReceivedRound != game.getRound()) {
      lastChancellorReceivedPolicies = new ArrayList<>(policies.size());
      for (Policy p : policies) {
        lastChancellorReceivedPolicies.add(p.getType());
      }
      lastChancellorReceivedRound = game.getRound();
    }

    boolean canVeto = game.isVetoUnlocked() && !game.didVetoOccurThisTurn();

    if (policies.get(0).getType() == policies.get(1).getType()) {
      Policy.Type policyType = policies.get(0).getType();
      if (canVeto && policyType == Policy.Type.FASCIST && myId == Identity.LIBERAL) {
        game.chancellorVeto();
        return true;
      } else if (canVeto && policyType == Policy.Type.LIBERAL && myPlayerData.isFascist()) {
        String president = game.getCurrentPresident();
        if (knownPlayerRoles.containsKey(president)) {
          Identity presidentId = knownPlayerRoles.get(president);
          if (presidentId == Identity.HITLER || presidentId == Identity.FASCIST) {
            game.chancellorVeto();
            return true;
          }
        }
      }
      game.chancellorEnactPolicy(0);
    } else {
      if (myId == Identity.FASCIST) {
        game.chancellorEnactPolicy(tryGetIndexOfPolicy(policies, Policy.Type.FASCIST));
      } else if (myId == Identity.HITLER) {
        if (isFascistInDanger(game)) {
          game.chancellorEnactPolicy(tryGetIndexOfPolicy(policies, Policy.Type.FASCIST));
        } else {
          game.chancellorEnactPolicy(tryGetIndexOfPolicy(policies, Policy.Type.LIBERAL));
        }
      } else {
        game.chancellorEnactPolicy(tryGetIndexOfPolicy(policies, Policy.Type.LIBERAL));
      }
    }
    return true;
  }

  private boolean handlePresidentVeto(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }

    Identity myId = getEffectiveIdentity();
    List<Policy> policies = game.getChancellorLegislativeChoices();

    if (policies.get(0).getType() == policies.get(1).getType()) {
      Policy.Type policyType = policies.get(0).getType();
      if (myId == Identity.LIBERAL) {
        boolean shouldAllowVeto = policyType == Policy.Type.FASCIST;
        game.presidentialVeto(shouldAllowVeto);
        updateReputation(game.getCurrentChancellor(), shouldAllowVeto ? 4 : -4);
      } else {
        game.presidentialVeto(policyType == Policy.Type.LIBERAL);
      }
    } else {
      game.presidentialVeto(false);
      updateReputation(game.getCurrentChancellor(), -1);
    }
    return true;
  }

  private boolean handlePresidentialPowerPeek(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    game.getPeek();
    game.endPeek();
    return true;
  }

  private boolean handlePresidentialPowerInvestigate(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    List<Player> candidates = new ArrayList<>();
    for (Player p : removeDeadPlayersAndSelf(game.getPlayerList())) {
      if (!p.hasBeenInvestigated()) {
        candidates.add(p);
      }
    }
    String selectedPlayer;
    if (getEffectiveIdentity() == Identity.LIBERAL) {
      selectedPlayer = chooseRandomPlayerWeighted(candidates, 1f, 0, -0.4f, 0.5f);
    } else {
      selectedPlayer = chooseRandomPlayerWeighted(candidates, 1f, 1f, 1f, 0.5f);
    }
    knownPlayerRoles.put(selectedPlayer, game.investigatePlayer(selectedPlayer));
    return true;
  }

  private boolean handlePresidentialPowerElection(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    List<Player> playerList = removeDeadPlayersAndSelf(game.getPlayerList());
    String selectedPlayer;
    if (getEffectiveIdentity() == Identity.LIBERAL) {
      selectedPlayer = chooseRandomPlayerWeighted(playerList, -0.8f, 0, 1f, 0.5f);
    } else {
      selectedPlayer = chooseRandomPlayerWeighted(playerList, 1f, 1f, 0.5f, 0.5f);
    }
    game.electNextPresident(selectedPlayer);
    return true;
  }

  private boolean handlePresidentialPowerExecution(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }

    List<Player> playerList = removeDeadPlayersAndSelf(game.getPlayerList());
    String selectedPlayer;
    if (getEffectiveIdentity() == Identity.LIBERAL) {
      selectedPlayer = chooseRandomPlayerWeighted(playerList, 1f, 1f, -0.4f, 0);
    } else {
      // Fascist/Hitler avoids executing known Hitler
      List<Player> nonHitler = new ArrayList<>();
      for (Player p : playerList) {
        if (knownPlayerRoles.get(p.getUsername()) != Identity.HITLER) {
          nonHitler.add(p);
        }
      }
      List<Player> pool = nonHitler.isEmpty() ? playerList : nonHitler;
      selectedPlayer = chooseRandomPlayerWeighted(pool, 0.5f, 0, 1f, 0);
    }
    game.executePlayer(selectedPlayer);
    return true;
  }

  private boolean handlePresidentialPowerBanChancellor(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    List<Player> candidates = removeDeadPlayersAndSelf(game.getPlayerList());
    String selectedPlayer;
    if (getEffectiveIdentity() == Identity.LIBERAL) {
      selectedPlayer = chooseRandomPlayerWeighted(candidates, 1f, 1f, 0.1f, 0.1f);
    } else {
      selectedPlayer = chooseRandomPlayerWeighted(candidates, 0.1f, 0f, 1f, 0.2f);
    }
    game.banChancellor(selectedPlayer);
    return true;
  }

  private boolean handlePresidentialPowerBlueAudit(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    List<Policy> auditCards = game.getBlueAuditCards();
    int choice = -1;
    if (getEffectiveIdentity() == Identity.LIBERAL) {
      int fascistIdx = tryGetIndexOfPolicy(auditCards, Policy.Type.FASCIST);
      if (fascistIdx >= 0) {
        choice = fascistIdx;
      }
    } else {
      int liberalIdx = tryGetIndexOfPolicy(auditCards, Policy.Type.LIBERAL);
      if (liberalIdx >= 0) {
        choice = liberalIdx;
      }
    }
    game.resolveBlueAudit(choice);
    return true;
  }

  private boolean handlePresidentialPowerBlueImmunity(SecretHitlerGame game) {
    if (!game.getCurrentPresident().equals(myName)) {
      return false;
    }
    List<Player> others = removeDeadPlayersAndSelf(game.getPlayerList());
    String target = myName;

    if (getEffectiveIdentity() == Identity.HITLER) {
      target = myName;
    } else if (getEffectiveIdentity() == Identity.FASCIST) {
      // Protect known Hitler if alive; otherwise self or fellow fascist
      for (Player p : others) {
        if (knownPlayerRoles.get(p.getUsername()) == Identity.HITLER) {
          target = p.getUsername();
          break;
        }
      }
    } else {
      // Liberal: protect self or a trusted liberal
      if (!others.isEmpty() && random.nextDouble() >= 0.4) {
        target = chooseRandomPlayerWeighted(others, 0.05f, 0.05f, 1f, 0.2f);
      }
    }

    game.grantImmunity(target);
    return true;
  }

  private String buildRealisticDeclaration(SecretHitlerGame game, boolean asPresident) {
    List<RoundRecord> history = game.getRoundHistory();
    RoundRecord latest = history.get(history.size() - 1);
    Policy.Type enacted = latest.getEnactedPolicy() != null ? latest.getEnactedPolicy().getType() : Policy.Type.FASCIST;
    int expectedSize = asPresident ? latest.getPresidentDrawSize() : SecretHitlerGame.CHANCELLOR_DRAW_SIZE;

    int reds = 0;
    int blues = 0;
    List<Policy.Type> actual = asPresident
        ? (lastPresidentDrawnRound == game.getRound() ? lastPresidentDrawnPolicies : null)
        : (lastChancellorReceivedRound == game.getRound() ? lastChancellorReceivedPolicies : null);

    if (actual != null && actual.size() == expectedSize) {
      for (Policy.Type t : actual) {
        if (t == Policy.Type.FASCIST) {
          reds++;
        } else {
          blues++;
        }
      }
    } else {
      if (enacted == Policy.Type.FASCIST) {
        reds = expectedSize;
      } else {
        blues = expectedSize;
      }
    }

    // Fascists and Hitler sometimes lie about holding all Red cards when enacting Fascist
    if (myPlayerData.isFascist() && enacted == Policy.Type.FASCIST && blues > 0 && random.nextDouble() < 0.7) {
      reds = expectedSize;
      blues = 0;
    }

    return RoundRecord.formatClaim(reds, blues);
  }

  private boolean handlePostLegislative(SecretHitlerGame game) {
    String president = game.getCurrentPresident();
    String chancellor = game.getCurrentChancellor();

    // CPU Chancellor submits declaration during POST_LEGISLATIVE
    if (myName.equals(chancellor) && !myName.equals(president) && game.canPlayerDeclare(myName)) {
      game.registerDeclaration(myName, buildRealisticDeclaration(game, false));
      return true;
    }

    if (myName.equals(president)) {
      // Give a living CPU Chancellor one chance to declare first in the same loop pass
      if (chancellor != null
          && !chancellor.equals(myName)
          && game.canPlayerDeclare(chancellor)
          && game.getPlayer(chancellor).isCpu()
          && game.getPlayer(chancellor).isAlive()
          && lastPostLegYieldRound != game.getRound()) {
        lastPostLegYieldRound = game.getRound();
        return false;
      }

      if (game.canPlayerDeclare(myName)) {
        game.registerDeclaration(myName, buildRealisticDeclaration(game, true));
      }
      game.endPresidentialTerm();
      return true;
    }
    return false;
  }

  /**
   * Returns the name of a player, chosen by weighted random.
   */
  public String chooseRandomPlayerWeighted(List<Player> playerList,
      float fascistWeight, float hitlerWeight, float liberalWeight,
      float userBias) {

    playerList = new ArrayList<Player>(playerList);

    float totalWeight = 0f;
    float[] playerMinThreshold = new float[playerList.size()];

    for (int i = 0; i < playerList.size(); i++) {
      Player currPlayer = playerList.get(i);
      String currPlayerName = currPlayer.getUsername();
      float currWeight = 0f;

      if (!myName.equals(currPlayerName) && currPlayer.isAlive()) {
        if (knownPlayerRoles.containsKey(currPlayerName)) {
          Identity currId = knownPlayerRoles.get(currPlayerName);
          if (currId == Identity.FASCIST) {
            currWeight = fascistWeight;
          } else if (currId == Identity.HITLER) {
            currWeight = hitlerWeight;
          } else {
            currWeight = liberalWeight;
          }
        } else {
          int reputation = playerReputation.getOrDefault(currPlayerName, 0);
          float t = (reputation + MAX_REPUTATION) / (2f * MAX_REPUTATION);
          currWeight = t * liberalWeight + (1f - t) * fascistWeight;
        }

        if (!currPlayer.isCpu()) {
          currWeight += userBias;
        }
      }

      currWeight = Math.max(currWeight, 0f);

      if (currWeight < 0.000001f) {
        currWeight = 0f;
        playerMinThreshold[i] = -1f;
      } else {
        totalWeight += currWeight;
        playerMinThreshold[i] = totalWeight;
      }
    }

    int index = getWeightedRandomIndex(playerMinThreshold);
    return playerList.get(index).getUsername();
  }

  private int getWeightedRandomIndex(float[] weights) {
    float totalWeight = 0;
    for (int i = 0; i < weights.length; i++) {
      if (weights[i] > 0) {
        totalWeight += 1;
      }
    }

    float t = (float) (totalWeight * random.nextDouble());
    int lastValidIndex = 0;

    for (int i = 0; i < weights.length; i++) {
      if (weights[i] > 0f) {
        lastValidIndex = i;
        if (t >= totalWeight - weights[i]) {
          return i;
        }
      }
    }
    return lastValidIndex;
  }

  @Override
  public int compareTo(CpuPlayer o) {
    return this.myName.compareTo(o.myName);
  }

  private void readObject(java.io.ObjectInputStream in) throws IOException, ClassNotFoundException {
    in.defaultReadObject();
    random = new Random();
  }
}
