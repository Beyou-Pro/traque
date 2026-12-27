package dev.wyverncraft.beast.rules;

import java.util.List;
import java.util.stream.IntStream;

/** When, where and how often the great beasts appear by themselves, and when they leave. All the distances are in blocks. */
public final class Appearing {
    /** The world is cut in squares of this side. Each one holds a single great beast. */
    public static final int REGION = 256;
    /** How often each region with somebody around has a chance, and how many places are looked at around each player. */
    public static final int TICKS = 30 * 20, PLACES = 64;
    /** Between two of them, even across regions. */
    public static final int APART = 96;
    /** From a player: further than it notices them, and not further than what is loaded. */
    public static final int FROM_PLAYERS = 48, TO_PLAYERS = 128;
    /** From the beginning of the world, and from the bed of a player. */
    public static final int FROM_SPAWN = 128, FROM_BED = 96;
    /** Columns of free and nearly flat ground on each side of it, and how much higher or lower they may be. */
    public static final int ROOM = 3, SLOPE = 2;
    /** A region stays empty for this long after its beast is gone. */
    public static final int EMPTY_TICKS = 10 * 60 * 20;
    /** One that nobody wounded leaves once nobody has been this close for this long. */
    public static final int NEAR = 96, FORGOTTEN_TICKS = 5 * 60 * 20;
    /** How often one that is calm calls, and how close a player makes it stop. */
    public static final int CALL_TICKS = 2 * 60 * 20, CALLS_FROM = 40;

    private static final int NIGHT_FROM = 13000, NIGHT_TO = 23000, DAY = 24000;

    /** The moments that count. Rain and thunder hide the hour. */
    public enum Moment {
        CLEAR_DAY, CLEAR_NIGHT, RAIN, THUNDER;

        /**
         * @param rains whether something falls from the sky there: never in a desert
         */
        public static Moment of(long dayTime, boolean rains, boolean thunders) {
            long hour = Math.floorMod(dayTime, DAY);
            return rains ? thunders ? THUNDER : RAIN : hour >= NIGHT_FROM && hour < NIGHT_TO ? CLEAR_NIGHT : CLEAR_DAY;
        }
    }

    private Appearing() {}

    /**
     * Which one appears, if any.
     *
     * @param chances of each species at this moment, out of 100. Above 100 in all, one always comes and each keeps its share.
     * @param random  from 0 included to 1 excluded
     * @return its place in the list, or -1 for none
     */
    public static int pick(List<Float> chances, double random) {
        double all = Math.max(100, chances.stream().mapToDouble(chance -> Math.max(0, chance)).sum()), at = random * all;
        for (int i = 0; i < chances.size(); i++) {
            double chance = Math.max(0, chances.get(i));
            if (at < chance) {
                return i;
            }
            at -= chance;
        }
        return -1;
    }

    /** One number for each region. */
    public static long region(int x, int z) {
        return (long) Math.floorDiv(x, REGION) << 32 | Math.floorDiv(z, REGION) & 0xFFFFFFFFL;
    }

    /** @param heights of the ground around it */
    public static boolean isFlat(int ground, IntStream heights) {
        return heights.allMatch(height -> Math.abs(height - ground) <= SLOPE);
    }

    /** @param seen when somebody was last close to it. The time goes on while it is not loaded. */
    public static boolean isForgotten(long now, long seen) {
        return now - seen >= FORGOTTEN_TICKS;
    }

    /** @param age ticks since it appeared */
    public static boolean calls(int age) {
        return age % CALL_TICKS == 1;
    }
}
