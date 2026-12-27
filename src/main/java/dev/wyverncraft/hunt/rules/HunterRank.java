package dev.wyverncraft.hunt.rules;

/**
 * The hunter rank of one player: it only follows the points of their hunts. No ceiling, and it gives neither health nor strength. It changes
 * neither what appears nor what can be attacked.
 */
public final class HunterRank {
    private HunterRank() {}

    /** Points needed for this rank, the first one being 1. */
    public static long threshold(int rank) {
        long above = rank - 1L;
        return 50 * above + 10 * above * above;
    }

    /** The highest rank whose threshold is reached. */
    public static int of(long points) {
        // The positive root of threshold(rank) = points, then the last word to whole numbers.
        int rank = 1 + (int) ((Math.sqrt(2500 + 40.0 * Math.max(0, points)) - 50) / 20);
        while (threshold(rank + 1) <= points) rank++;
        while (rank > 1 && threshold(rank) > points) rank--;
        return rank;
    }

    /** How far this rank is towards the next one, from 0 to 1. */
    public static float progress(long points) {
        int rank = of(points);
        long from = threshold(rank);
        return (float) (points - from) / (threshold(rank + 1) - from);
    }
}
