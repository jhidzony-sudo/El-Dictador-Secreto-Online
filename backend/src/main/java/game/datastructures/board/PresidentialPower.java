package game.datastructures.board;

/**
 * Presidential powers are triggered when a set number of policies have been enacted.
 * These vary between each {@code Board}.
 */
public enum PresidentialPower {
    NONE,
    PEEK,
    INVESTIGATE,
    EXECUTION,
    ELECTION,
    BAN_CHANCELLOR,
    BLUE_AUDIT,
    BLUE_IMMUNITY
}
