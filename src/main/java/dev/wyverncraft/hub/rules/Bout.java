package dev.wyverncraft.hub.rules;

/**
 * One arm wrestling match: a countdown, then each press pulls the balance by one towards the side that pressed. It ends at full tilt or
 * when the time is up.
 */
public final class Bout {
    public static final int COUNTDOWN_TICKS = 3 * 20, PULLING_TICKS = 20 * 20;
    /** Presses ahead that pin the other hand. */
    public static final int FULL_TILT = 20;
    /** About what a fast human does. More is lost, so a program that clicks gains nothing over one. */
    public static final int MOST_PER_SECOND = 10;
    /** Presses that may come together, for fingers and networks that are not regular. */
    static final int TOGETHER = 3;
    private static final int PRESS_COST = 20 / MOST_PER_SECOND;

    public enum Side {
        FIRST, SECOND;

        public Side other() {
            return this == FIRST ? SECOND : FIRST;
        }
    }

    public enum Phase { COUNTDOWN, PULLING, OVER }

    private Phase phase = Phase.COUNTDOWN;
    private int left = COUNTDOWN_TICKS;
    private int balance;
    /** What each side may still spend on presses. One comes back every tick. */
    private final int[] breath = {PRESS_COST, PRESS_COST};
    /** Of this tick. They count together at its end, so that nobody wins by being read first. */
    private int pull;
    private Side winner;

    /** @return whether it counts */
    public boolean press(Side side) {
        if (phase != Phase.PULLING || breath[side.ordinal()] < PRESS_COST) {
            return false;
        }
        breath[side.ordinal()] -= PRESS_COST;
        pull += side == Side.FIRST ? 1 : -1;
        return true;
    }

    public void tick() {
        if (phase == Phase.OVER) {
            return;
        }
        left--;
        if (phase == Phase.COUNTDOWN) {
            if (left == 0) {
                phase = Phase.PULLING;
                left = PULLING_TICKS;
            }
            return;
        }
        balance = Math.clamp(balance + pull, -FULL_TILT, FULL_TILT);
        pull = 0;
        for (int side = 0; side < 2; side++) {
            breath[side] = Math.min(TOGETHER * PRESS_COST, breath[side] + 1);
        }
        if (left == 0 || Math.abs(balance) == FULL_TILT) {
            end(balance == 0 ? null : balance > 0 ? Side.FIRST : Side.SECOND);
        }
    }

    /** This side gives up. Nothing changes once the match is over. */
    public void forfeit(Side side) {
        if (phase != Phase.OVER) {
            end(side.other());
        }
    }

    private void end(Side won) {
        phase = Phase.OVER;
        left = 0;
        winner = won;
    }

    public Phase phase() {
        return phase;
    }

    /** Ticks before the end of this phase. */
    public int left() {
        return left;
    }

    /** From -{@link #FULL_TILT}, the second side wins, to {@link #FULL_TILT}, the first one does. */
    public int balance() {
        return balance;
    }

    /** Null before the end, and for a draw. */
    public Side winner() {
        return winner;
    }
}
