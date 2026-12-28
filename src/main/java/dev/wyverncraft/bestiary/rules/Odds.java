package dev.wyverncraft.bestiary.rules;

/** What a loot table gives of one item, counted by trying it many times: whatever the table is made of, the bestiary can tell it. */
public final class Odds {
    /** Enough to tell 5 % apart. */
    public static final int TRIES = 4000;
    private static final int STEP = 5;

    private int found, least = Integer.MAX_VALUE, most;

    /** One try gave this many, at least one. */
    public void found(int count) {
        found++;
        least = Math.min(least, count);
        most = Math.max(most, count);
    }

    public int least() {
        return least;
    }

    public int most() {
        return most;
    }

    /** By steps of 5 from 10 on, as the tries are never quite right. Only what always comes is 100, and nothing that came is 0. */
    public int percent(int tries) {
        if (found == tries) {
            return 100;
        }
        float exact = 100f * found / tries;
        return Math.clamp(exact < 2 * STEP ? Math.round(exact) : STEP * Math.round(exact / STEP), 1, 99);
    }
}
