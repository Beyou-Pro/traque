package dev.wyverncraft.bestiary.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ObservationTest {
    private static Observation watch(Observation from, int beast, int since, int ticks) {
        for (int i = 0; i < ticks; i++) {
            from = from.see(beast, since + i);
        }
        return from;
    }

    @Test
    void fiveSecondsAreEnoughOnce() {
        var almost = watch(Observation.NONE, 7, 40, 99);
        assertFalse(almost.isJustEnough());
        var enough = almost.see(7, 139);
        assertTrue(enough.isJustEnough());
        assertEquals(1, enough.progress());
        assertFalse(enough.see(7, 140).isJustEnough());
        assertEquals(1, enough.see(7, 140).progress());
    }

    @Test
    void itMayLeaveTheViewForAMoment() {
        var half = watch(Observation.NONE, 7, 0, 50);
        assertEquals(51, half.see(7, 49 + 10).ticks());
        assertEquals(1, half.see(7, 49 + 11).ticks());
        assertTrue(half.isGoingOn(59));
        assertFalse(half.isGoingOn(60));
    }

    @Test
    void anotherBeastBeginsAgain() {
        assertEquals(1, watch(Observation.NONE, 7, 0, 50).see(8, 50).ticks());
    }

    @Test
    void nothingIsWatchedAtFirst() {
        assertFalse(Observation.NONE.isGoingOn(0));
        assertFalse(Observation.NONE.isGoingOn(1000));
    }
}
