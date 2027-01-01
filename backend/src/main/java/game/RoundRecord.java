package game;

import game.datastructures.Policy;

import java.io.Serializable;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Immutable-by-round record for the Libro de Actas, storing the outcome of an
 * enacted policy, the votes that preceded it, and optional President/Chancellor
 * hand declarations with automatic contradiction detection.
 */
public class RoundRecord implements Serializable {
    private static final long serialVersionUID = 1L;

    private final int round;
    private final String president;
    private final String chancellor;
    private final Policy enactedPolicy;
    private final boolean byChaos;
    private final Map<String, Boolean> votes;
    private final int presidentDrawSize;
    private final boolean votesSecret;
    private final int yesCount;
    private final int noCount;

    private String presidentClaim;
    private String chancellorClaim;
    private boolean contradiction;

    public RoundRecord(
            int round,
            String president,
            String chancellor,
            Policy enactedPolicy,
            boolean byChaos,
            Map<String, Boolean> votes,
            int presidentDrawSize) {
        this(round, president, chancellor, enactedPolicy, byChaos, votes, presidentDrawSize, false);
    }

    public RoundRecord(
            int round,
            String president,
            String chancellor,
            Policy enactedPolicy,
            boolean byChaos,
            Map<String, Boolean> votes,
            int presidentDrawSize,
            boolean votesSecret) {
        this.round = round;
        this.president = president;
        this.chancellor = chancellor;
        this.enactedPolicy = enactedPolicy;
        this.byChaos = byChaos;
        Map<String, Boolean> rawVotes = votes != null ? new HashMap<>(votes) : new HashMap<>();
        int yes = 0;
        int no = 0;
        for (Boolean v : rawVotes.values()) {
            if (Boolean.TRUE.equals(v)) {
                yes++;
            } else {
                no++;
            }
        }
        this.yesCount = yes;
        this.noCount = no;
        this.votesSecret = votesSecret;
        this.votes = votesSecret ? new HashMap<>() : rawVotes;
        this.presidentDrawSize = presidentDrawSize > 0 ? presidentDrawSize : SecretHitlerGame.PRESIDENT_DRAW_SIZE;
        this.presidentClaim = null;
        this.chancellorClaim = null;
        this.contradiction = false;
    }

    public int getRound() {
        return round;
    }

    public String getPresident() {
        return president;
    }

    public String getChancellor() {
        return chancellor;
    }

    public Policy getEnactedPolicy() {
        return enactedPolicy;
    }

    public boolean isByChaos() {
        return byChaos;
    }

    public Map<String, Boolean> getVotes() {
        return votesSecret ? new HashMap<>() : new HashMap<>(votes);
    }

    public boolean isVotesSecret() {
        return votesSecret;
    }

    public int getYesCount() {
        return yesCount;
    }

    public int getNoCount() {
        return noCount;
    }

    public int getPresidentDrawSize() {
        return presidentDrawSize;
    }

    public String getPresidentClaim() {
        return presidentClaim;
    }

    public String getChancellorClaim() {
        return chancellorClaim;
    }

    public boolean isContradiction() {
        return contradiction;
    }

    public void setPresidentClaim(String claim) {
        this.presidentClaim = claim;
        recomputeContradiction();
    }

    public void setChancellorClaim(String claim) {
        this.chancellorClaim = claim;
        recomputeContradiction();
    }

    /**
     * Parses a declaration string such as "2R1A", "3R", "3A", "1R1A", "4R", "2R2A"
     * into a two-element array {@code [redCount, blueCount]}.
     *
     * @throws IllegalArgumentException if the string is invalid.
     */
    public static int[] parseClaimCounts(String rawClaim) {
        if (rawClaim == null || rawClaim.isBlank()) {
            throw new IllegalArgumentException("La declaración no puede estar vacía.");
        }
        String s = rawClaim.trim().toUpperCase(Locale.ROOT);
        int reds = -1;
        int blues = -1;
        int i = 0;
        while (i < s.length()) {
            char digitChar = s.charAt(i);
            if (digitChar < '0' || digitChar > '9') {
                throw new IllegalArgumentException("Formato de declaración inválido: '" + rawClaim + "'.");
            }
            int count = digitChar - '0';
            i++;
            if (i >= s.length()) {
                throw new IllegalArgumentException("Formato de declaración inválido: '" + rawClaim + "'.");
            }
            char color = s.charAt(i);
            i++;
            if (color == 'R' || color == 'F') {
                if (reds != -1) {
                    throw new IllegalArgumentException("Declaración duplicada para rojas: '" + rawClaim + "'.");
                }
                reds = count;
            } else if (color == 'A' || color == 'L') {
                if (blues != -1) {
                    throw new IllegalArgumentException("Declaración duplicada para azules: '" + rawClaim + "'.");
                }
                blues = count;
            } else {
                throw new IllegalArgumentException("Color de ley inválido en declaración: '" + rawClaim + "'.");
            }
        }
        int finalReds = reds == -1 ? 0 : reds;
        int finalBlues = blues == -1 ? 0 : blues;
        if (finalReds + finalBlues <= 0) {
            throw new IllegalArgumentException("La declaración debe incluir al menos una carta.");
        }
        return new int[]{finalReds, finalBlues};
    }

    /**
     * Canonicalizes a parsed [reds, blues] pair into standard Spanish claim notation
     * (e.g. "3R", "2R1A", "1R1A", "2A").
     */
    public static String formatClaim(int reds, int blues) {
        if (blues == 0) {
            return reds + "R";
        }
        if (reds == 0) {
            return blues + "A";
        }
        return reds + "R" + blues + "A";
    }

    private void recomputeContradiction() {
        boolean conflict = false;
        Policy.Type enactedType = enactedPolicy != null ? enactedPolicy.getType() : null;
        int[] presCounts = presidentClaim != null ? parseClaimCounts(presidentClaim) : null;
        int[] chanCounts = chancellorClaim != null ? parseClaimCounts(chancellorClaim) : null;

        if (presCounts != null && enactedType != null) {
            if (enactedType == Policy.Type.FASCIST && presCounts[0] < 1) {
                conflict = true;
            }
            if (enactedType == Policy.Type.LIBERAL && presCounts[1] < 1) {
                conflict = true;
            }
        }

        if (chanCounts != null && enactedType != null) {
            if (enactedType == Policy.Type.FASCIST && chanCounts[0] < 1) {
                conflict = true;
            }
            if (enactedType == Policy.Type.LIBERAL && chanCounts[1] < 1) {
                conflict = true;
            }
        }

        if (presCounts != null && chanCounts != null) {
            if (chanCounts[0] > presCounts[0] || chanCounts[1] > presCounts[1]) {
                conflict = true;
            }
        }

        this.contradiction = conflict;
    }
}
