package dev.wyverncraft.beast.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.EnumSet;
import java.util.Set;

import static dev.wyverncraft.beast.rules.CorvalithMove.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithMoveTest {
    private static Set<CorvalithMove> choices(double distance, double angle, boolean broken) {
        Set<CorvalithMove> all = EnumSet.noneOf(CorvalithMove.class);
        for (double roll = 0; roll < 1; roll += 0.05) {
            CorvalithMove move = choose(distance, angle, broken, null, roll);
            if (move != null) all.add(move);
        }
        return all;
    }

    @Test
    void theAttackSuitsThePlaceOfTheTarget() {
        assertEquals(EnumSet.of(KICK, SWEEP), choices(2, 0, false));
        assertEquals(EnumSet.of(SWEEP), choices(2, 170, false));
        assertEquals(EnumSet.of(POUNCE, SHARDS), choices(6, 0, false));
        assertEquals(EnumSet.of(POUNCE), choices(9, 0, false));
        assertNull(choose(15, 0, false, null, 0.5));
    }

    @Test
    void aBrokenTailLeavesOnlyShortAttacks() {
        assertEquals(EnumSet.of(KICK, STUMP_SWEEP), choices(2, 0, true));
        assertEquals(EnumSet.noneOf(CorvalithMove.class), choices(6, 0, true));
        assertTrue(STUMP_SWEEP.move().damage() < SWEEP.move().damage());
    }

    @Test
    void neverTwiceTheSameWhileItHasAChoice() {
        for (double roll = 0; roll < 1; roll += 0.05) {
            assertNotEquals(KICK, choose(2, 0, false, KICK, roll));
        }
        assertEquals(POUNCE, choose(9, 0, false, POUNCE, 0.5));
    }

    @Test
    void theTailGoesAllTheWayRound() {
        assertEquals(0, SWEEP.turn(0));
        assertEquals(0, SWEEP.turn(SWEEP.move().hitsFrom()));
        assertEquals(-360, SWEEP.turn(SWEEP.move().hitsTo() + 1), 1e-9);
        assertEquals(0, KICK.turn(12));
        // Every side is hit at one moment.
        for (int angle = 0; angle < 360; angle += 15) {
            double left = 3 * Math.sin(Math.toRadians(angle)), forward = 3 * Math.cos(Math.toRadians(angle));
            boolean hit = false;
            for (int tick = 0; tick < SWEEP.move().ticks(); tick++) {
                hit |= SWEEP.move().hurts(tick, left, forward, 0.3, 0, 1.8);
            }
            assertTrue(hit, "angle " + angle);
        }
    }

    /** With the gravity of the game, the leap comes down while the pounce still hurts. */
    @Test
    void theLeapLandsWhileItHurts() {
        double height = 0, speed = LEAP_UP;
        int tick = LEAP_TICK;
        do {
            height += speed;
            speed = (speed - 0.08) * 0.98;
            tick++;
        } while (height > 0);
        assertTrue(POUNCE.move().isHitting(tick), "lands at " + tick);
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "0.5, 0", "7, 6.2", "50, 11"})
    void theLeapStopsBeforeItsTarget(double distance, double leapt) {
        assertEquals(leapt, leapStep(distance) * LEAP_TICKS, 1e-9);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 30, 69})
    void staggeringHurtsNobody(int tick) {
        assertTrue(!STAGGER.move().hurts(tick, 0, 0, 0.3, 0, 1.8));
    }
}
