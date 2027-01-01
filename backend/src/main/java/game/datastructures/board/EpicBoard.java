package game.datastructures.board;

import game.datastructures.Policy;

/**
 * Epic Mode board (5-10 players):
 * - 7 Democratic (Blue) policies to win
 * - 8 Authoritarian (Red) policies to win
 * - Hitler Chancellor victory enabled at >= 5 Red policies
 * - Veto unlocked at >= 6 Red policies
 * - Red powers: 2=INVESTIGATE, 3=PEEK, 4=ELECTION, 5=BAN_CHANCELLOR, 6=EXECUTION, 7=EXECUTION
 * - Blue powers: 3=BLUE_AUDIT, 5=BLUE_IMMUNITY
 */
public class EpicBoard extends Board {
    private static final long serialVersionUID = 1L;

    public static final int EPIC_LIBERAL_TO_WIN = 7;
    public static final int EPIC_FASCIST_TO_WIN = 8;
    public static final int EPIC_MIN_FOR_HITLER_WIN = 5;
    public static final int EPIC_VETO_UNLOCK = 6;

    public EpicBoard() {
        super(EPIC_LIBERAL_TO_WIN, EPIC_FASCIST_TO_WIN, EPIC_MIN_FOR_HITLER_WIN, EPIC_VETO_UNLOCK);
    }

    @Override
    public PresidentialPower getActivatedPower() {
        if (getLastEnactedPolicyCard() == null) {
            return PresidentialPower.NONE;
        }
        if (getLastEnactedType() == Policy.Type.FASCIST) {
            switch (getNumFascistPolicies()) {
                case 2:
                    return PresidentialPower.INVESTIGATE;
                case 3:
                    return PresidentialPower.PEEK;
                case 4:
                    return PresidentialPower.ELECTION;
                case 5:
                    return PresidentialPower.BAN_CHANCELLOR;
                case 6:
                case 7:
                    return PresidentialPower.EXECUTION;
                default:
                    return PresidentialPower.NONE;
            }
        } else {
            switch (getNumLiberalPolicies()) {
                case 3:
                    return PresidentialPower.BLUE_AUDIT;
                case 5:
                    return PresidentialPower.BLUE_IMMUNITY;
                default:
                    return PresidentialPower.NONE;
            }
        }
    }
}
