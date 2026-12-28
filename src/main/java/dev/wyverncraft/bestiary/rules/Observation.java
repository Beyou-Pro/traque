package dev.wyverncraft.bestiary.rules;

/**
 * How long a player has kept the same beast in the binoculars.
 *
 * @param beast its number in the world
 * @param ticks how long it was seen
 * @param last  when it was last seen, in ticks of the player
 */
public record Observation(int beast, int ticks, int last) {
    /** What it takes to know a species. */
    public static final int NEEDED = 5 * 20;
    /** It may leave the view for this long: a beast moves, and passes behind trees. */
    private static final int LOST_AFTER = 10;

    public static final Observation NONE = new Observation(-1, 0, -LOST_AFTER);

    /** This beast is in view now. */
    public Observation see(int seen, int now) {
        return new Observation(seen, seen == beast && isGoingOn(now) ? ticks + 1 : 1, now);
    }

    public boolean isGoingOn(int now) {
        return ticks > 0 && now >= last && now - last <= LOST_AFTER;
    }

    /** True at a single tick. */
    public boolean isJustEnough() {
        return ticks == NEEDED;
    }

    /** From 0 to 1. */
    public float progress() {
        return Math.min(1, (float) ticks / NEEDED);
    }
}
