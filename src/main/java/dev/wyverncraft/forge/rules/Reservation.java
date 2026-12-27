package dev.wyverncraft.forge.rules;

import java.util.Arrays;

/**
 * Which stack pays for which line of a price. Two lines may accept the same item, and an item only pays once: when a line finds
 * nothing left, another one gives it a stack back and looks elsewhere.
 */
public final class Reservation {
    /** Whether an item of this stack can pay for this line. */
    public interface Accepts {
        boolean test(int line, int stack);
    }

    private final Accepts accepts;
    private final int[] free;
    /** By line, then by stack. */
    private final int[][] taken;
    private final int[] missing;

    /**
     * @param needs how many items each line asks for
     * @param stock how many items there are in each stack
     */
    public Reservation(int[] needs, int[] stock, Accepts accepts) {
        this.accepts = accepts;
        free = stock.clone();
        taken = new int[needs.length][stock.length];
        missing = needs.clone();
        for (int line = 0; line < needs.length; line++) {
            int found;
            do {
                found = find(line, missing[line], new boolean[needs.length]);
                missing[line] -= found;
            } while (found > 0 && missing[line] > 0);
        }
    }

    /** Gives this line up to that many more items, and tells how many. */
    private int find(int line, int most, boolean[] asked) {
        asked[line] = true;
        for (int stack = 0; stack < free.length; stack++) {
            if (free[stack] > 0 && accepts.test(line, stack)) {
                int found = Math.min(most, free[stack]);
                free[stack] -= found;
                taken[line][stack] += found;
                return found;
            }
        }
        for (int stack = 0; stack < free.length; stack++) {
            for (int other = 0; other < taken.length; other++) {
                if (!asked[other] && taken[other][stack] > 0 && accepts.test(line, stack)) {
                    int found = find(other, Math.min(most, taken[other][stack]), asked);
                    if (found > 0) {
                        taken[other][stack] -= found;
                        taken[line][stack] += found;
                        return found;
                    }
                }
            }
        }
        return 0;
    }

    public boolean isPaid() {
        return Arrays.stream(missing).allMatch(count -> count == 0);
    }

    /** Items that this line still lacks. */
    public int missing(int line) {
        return missing[line];
    }

    /** Items taken from this stack, for all the lines together. */
    public int taken(int stack) {
        return Arrays.stream(taken).mapToInt(line -> line[stack]).sum();
    }
}
