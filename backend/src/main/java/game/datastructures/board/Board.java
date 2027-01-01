package game.datastructures.board;

import game.datastructures.Policy;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public abstract class Board implements Serializable {
    private static final long serialVersionUID = 2L;

    protected final int fascistPoliciesToWin;
    protected final int liberalPoliciesToWin;

    // The minimum number of fascist policies required before
    // fascists can win by electing Hitler chancellor
    protected final int minPoliciesForChancellorVictory;

    // The minimum number of fascist policies required before veto power unlocks
    protected final int vetoUnlockThreshold;

    private int numFascistPolicies;
    private int numLiberalPolicies;

    private final List<Policy> enactedLiberalPolicies;
    private final List<Policy> enactedFascistPolicies;

    private Policy lastEnacted;

    /**
     * Constructs a new classic board (5 Liberal / 6 Fascist, Hitler win >= 3, Veto at 5).
     */
    public Board() {
        this(5, 6, 3, 5);
    }

    /**
     * Constructs a board with custom victory and veto thresholds.
     */
    protected Board(
            int liberalPoliciesToWin,
            int fascistPoliciesToWin,
            int minPoliciesForChancellorVictory,
            int vetoUnlockThreshold) {
        this.liberalPoliciesToWin = liberalPoliciesToWin;
        this.fascistPoliciesToWin = fascistPoliciesToWin;
        this.minPoliciesForChancellorVictory = minPoliciesForChancellorVictory;
        this.vetoUnlockThreshold = vetoUnlockThreshold;
        this.numFascistPolicies = 0;
        this.numLiberalPolicies = 0;
        this.enactedLiberalPolicies = new ArrayList<>();
        this.enactedFascistPolicies = new ArrayList<>();
        this.lastEnacted = null;
    }

    /**
     * Enacts the given policy.
     *
     * @param policy the Policy to enact.
     * @throws IllegalStateException if the liberals or fascists have already won.
     *                               (isLiberalVictory() or isFascistVictory() is true)
     */
    public void enactPolicy(Policy policy) {
        if (isLiberalVictory() || isFascistVictory()) {
            throw new IllegalStateException("Cannot enact a policy when victory conditions were already reached.");
        }
        if (policy.getType() == Policy.Type.FASCIST) {
            numFascistPolicies++;
            enactedFascistPolicies.add(policy);
        } else {
            numLiberalPolicies++;
            enactedLiberalPolicies.add(policy);
        }
        lastEnacted = policy;
    }

    /**
     * Gets the type of the last enacted policy.
     *
     * @throws NullPointerException if no policy has been enacted yet.
     * @return the Policy.Type of the last policy enacted.
     */
    public Policy.Type getLastEnactedType() {
        if (lastEnacted == null) {
            throw new NullPointerException("No policy has been enacted yet");
        }
        return lastEnacted.getType();
    }

    /**
     * Gets the last enacted Policy card, or {@code null} if no policy has been enacted yet.
     */
    public Policy getLastEnactedPolicyCard() {
        return lastEnacted;
    }

    /**
     * Gets the ordered list of enacted Liberal (Blue) policies.
     */
    public List<Policy> getEnactedLiberalPolicies() {
        return new ArrayList<>(enactedLiberalPolicies);
    }

    /**
     * Gets the ordered list of enacted Fascist (Red) policies.
     */
    public List<Policy> getEnactedFascistPolicies() {
        return new ArrayList<>(enactedFascistPolicies);
    }

    public int getFascistPoliciesToWin() {
        return fascistPoliciesToWin;
    }

    public int getLiberalPoliciesToWin() {
        return liberalPoliciesToWin;
    }

    public int getMinPoliciesForChancellorVictory() {
        return minPoliciesForChancellorVictory;
    }

    public int getVetoUnlockThreshold() {
        return vetoUnlockThreshold;
    }

    public boolean isVetoUnlocked() {
        return getNumFascistPolicies() >= vetoUnlockThreshold;
    }

    /**
     * Gets the count of fascist policies.
     *
     * @return the number of fascist policies enacted.
     */
    public int getNumFascistPolicies() {
        return numFascistPolicies;
    }

    /**
     * Gets the count of liberal policies.
     *
     * @return the number of liberal policies enacted.
     */
    public int getNumLiberalPolicies() {
        return numLiberalPolicies;
    }

    /**
     * Determines whether the liberal party won by policy count.
     */
    public boolean isLiberalVictory() {
        return getNumLiberalPolicies() >= liberalPoliciesToWin;
    }

    /**
     * Determines whether the fascist party won by policy count.
     */
    public boolean isFascistVictory() {
        return getNumFascistPolicies() >= fascistPoliciesToWin;
    }

    /**
     * Gets whether the last policy activated a power.
     */
    public boolean hasActivatedPower() {
        return getActivatedPower() != PresidentialPower.NONE;
    }

    /**
     * Gets the presidential power (if any) that was activated by the last policy.
     */
    public PresidentialPower getActivatedPower() {
        return PresidentialPower.NONE;
    }

    public boolean fascistsCanWinByElection() {
        return getNumFascistPolicies() >= minPoliciesForChancellorVictory;
    }
}
