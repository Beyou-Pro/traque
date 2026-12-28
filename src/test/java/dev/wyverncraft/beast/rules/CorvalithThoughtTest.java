package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastThought.Pause;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;

import static dev.wyverncraft.beast.rules.CorvalithThought.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithThoughtTest {
    private static final int FIGHTS = 4000;
    private final Random random = new Random(12);

    private record Times(double mean, double chained, int longest) {}

    /** A long fight, checking on the way what must never happen. */
    private Times fight(CorvalithMove move, boolean limping) {
        int before = CHAIN_TICKS, chained = 0, longest = 0;
        double total = 0;
        for (int i = 0; i < FIGHTS; i++) {
            Pause<CorvalithThought> pause = next(move, limping, before, random::nextDouble);
            int ticks = pause == null ? 0 : pause.ticks();
            assertTrue(pause != null || before > 0, "never twice without a pause");
            assertTrue(before < LONG_FROM || ticks < LONG_FROM, "never two long ones in a row");
            assertTrue(pause == null || ticks >= 20, "long enough to be used");
            chained += pause == null ? 1 : 0;
            longest = Math.max(longest, ticks);
            total += ticks;
            before = ticks;
        }
        return new Times(total / FIGHTS, (double) chained / FIGHTS, longest);
    }

    @Test
    void aPauseLastsBetweenOneAndTwoSecondsAndAHalf() {
        Times light = fight(CorvalithMove.KICK, false);
        assertEquals(50, light.longest, 2);
        assertTrue(light.mean > 18 && light.mean < 32, "mean " + light.mean);
        assertTrue(light.chained > 0.15 && light.chained < 0.25, "chained " + light.chained);
    }

    @Test
    void itIsLongerAfterAGreatEffort() {
        Times great = fight(CorvalithMove.POUNCE, false);
        assertEquals(0, great.chained);
        assertTrue(great.mean > fight(CorvalithMove.KICK, false).mean + 5);
        assertEquals(CATCH_BREATH, next(CorvalithMove.SHARDS, false, 20, random::nextDouble).thought());
    }

    @Test
    void itIsLongerAndMoreFrequentWhenItLimps() {
        Times limping = fight(CorvalithMove.KICK, true), sound = fight(CorvalithMove.KICK, false);
        assertEquals(0, limping.chained);
        assertTrue(limping.mean > sound.mean + 5, limping.mean + " and " + sound.mean);
        assertTrue(limping.longest <= 65);
    }

    @Test
    void itDoesALittleOfEverything() {
        Set<CorvalithThought> seen = EnumSet.noneOf(CorvalithThought.class);
        for (int i = 0; i < 200; i++) {
            Pause<CorvalithThought> pause = next(CorvalithMove.SWEEP, true, 20, random::nextDouble);
            assertNotNull(pause);
            seen.add(pause.thought());
        }
        assertEquals(EnumSet.complementOf(EnumSet.of(CATCH_BREATH)), seen);
    }

    @Test
    void afterAFallItIsSoonBack() {
        assertEquals(new Pause<>(WATCH, 20), next(CorvalithMove.TOPPLE, true, 0, random::nextDouble));
    }
}
