package dev.wyverncraft.forge.rules;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationTest {
    /** The first line takes any wood, the second one only oak: the first has to leave the oak. */
    @Test
    void aLineGivesBackWhatAnotherNeeds() {
        boolean[][] accepts = {{true, true}, {true, false}};
        var paid = new Reservation(new int[] {3, 4}, new int[] {4, 3}, (line, stack) -> accepts[line][stack]);
        assertTrue(paid.isPaid());
        assertEquals(4, paid.taken(0));
        assertEquals(3, paid.taken(1));
        var short1 = new Reservation(new int[] {3, 4}, new int[] {4, 2}, (line, stack) -> accepts[line][stack]);
        assertFalse(short1.isPaid());
        assertEquals(1, short1.missing(0) + short1.missing(1));
    }

    @Test
    void theSameItemNeverPaysTwice() {
        assertFalse(new Reservation(new int[] {1, 1}, new int[] {1}, (line, stack) -> true).isPaid());
        assertTrue(new Reservation(new int[] {1, 1}, new int[] {2}, (line, stack) -> true).isPaid());
    }

    /** Against every way to share the stacks. */
    @Test
    void neverWorseThanTheBestWay() {
        var random = new Random(7);
        for (int round = 0; round < 3000; round++) {
            int lines = 1 + random.nextInt(3), stacks = 1 + random.nextInt(4);
            int[] needs = random.ints(lines, 1, 4).toArray(), stock = random.ints(stacks, 0, 4).toArray();
            boolean[][] accepts = new boolean[lines][stacks];
            for (var line : accepts) {
                for (int i = 0; i < stacks; i++) line[i] = random.nextInt(3) > 0;
            }
            var found = new Reservation(needs, stock, (line, stack) -> accepts[line][stack]);
            int missing = 0, taken = 0, asked = 0;
            for (int line = 0; line < lines; line++) {
                missing += found.missing(line);
                asked += needs[line];
            }
            for (int stack = 0; stack < stacks; stack++) {
                assertTrue(found.taken(stack) <= stock[stack]);
                taken += found.taken(stack);
            }
            assertEquals(asked - missing, taken);
            assertEquals(best(needs.clone(), stock.clone(), accepts, 0), taken);
        }
    }

    /** The most items that can be used, trying each item of each stack for each line. */
    private static int best(int[] needs, int[] stock, boolean[][] accepts, int stack) {
        if (stack == stock.length) {
            return 0;
        }
        if (stock[stack] == 0) {
            return best(needs, stock, accepts, stack + 1);
        }
        stock[stack]--;
        int best = best(needs, stock, accepts, stack);
        for (int line = 0; line < needs.length; line++) {
            if (needs[line] > 0 && accepts[line][stack]) {
                needs[line]--;
                best = Math.max(best, 1 + best(needs, stock, accepts, stack));
                needs[line]++;
            }
        }
        stock[stack]++;
        return best;
    }
}
