package dev.wyverncraft.hub.rules;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GroundsTest {
    @Test
    void theSpiralTakesEachPlaceOnceAndTheClosestRingsFirst() {
        Set<List<Integer>> seen = new HashSet<>();
        for (int i = 0; i < 49; i++) {
            int[] at = Grounds.spiral(i);
            assertTrue(seen.add(List.of(at[0], at[1])), "twice: " + i);
            int ring = i == 0 ? 0 : i < 9 ? 1 : i < 25 ? 2 : 3;
            assertEquals(ring, Math.max(Math.abs(at[0]), Math.abs(at[1])), "ring of " + i);
        }
    }

    @Test
    void peaceIsAFlatCircle() {
        assertTrue(Grounds.isInside(100, 0));
        assertFalse(Grounds.isInside(101, 0));
        assertFalse(Grounds.isInside(80, 80));
    }

    @Test
    void theLandGoesFromTheHubToItsOwnLevelWithoutALedge() {
        assertEquals(70, Grounds.height(70, 90, 0));
        assertEquals(90, Grounds.height(70, 90, Grounds.SLOPE + 1));
        int before = 70;
        for (int outside = 1; outside <= Grounds.SLOPE + 1; outside++) {
            int height = Grounds.height(70, 90, outside);
            assertTrue(height >= before && height - before <= 3, "step at " + outside);
            before = height;
        }
    }

    @Test
    void theHubItselfIsNotOutside() {
        assertEquals(0, Grounds.outside(0, Grounds.SIZE - 1));
        assertEquals(1, Grounds.outside(-1, 10));
        assertEquals(5, Grounds.outside(Grounds.SIZE + 2, -4));
    }

    @Test
    void lessEvenLandIsAcceptedFurtherAway() {
        assertTrue(Grounds.isEven(4, 0));
        assertFalse(Grounds.isEven(5, 0));
        assertTrue(Grounds.isEven(5, 60));
    }
}
