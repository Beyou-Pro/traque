package dev.wyverncraft.beast.rules;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static dev.wyverncraft.beast.rules.CorvalithSize.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithSizeTest {
    @Test
    void mostAreInTheMiddleAndNoneIsOutside() {
        var random = new Random(3);
        int count = 20000, middle = 0, edges = 0;
        double sum = 0, third = (LARGEST - SMALLEST) / 3, tenth = (LARGEST - SMALLEST) / 10;
        for (int i = 0; i < count; i++) {
            float height = CorvalithSize.random(random::nextDouble);
            assertTrue(height >= SMALLEST && height <= LARGEST);
            sum += height;
            middle += Math.abs(height - (SMALLEST + LARGEST) / 2) < third / 2 ? 1 : 0;
            edges += height < SMALLEST + tenth || height > LARGEST - tenth ? 1 : 0;
        }
        assertEquals((SMALLEST + LARGEST) / 2, sum / count, 0.02);
        assertTrue(middle > count * 0.55, "middle third: " + middle);
        assertTrue(edges < count * 0.02 && edges > 0, "last tenths: " + edges);
    }

    @Test
    void theLimitsAreReachedAtTheEnds() {
        assertEquals(SMALLEST, CorvalithSize.random(() -> 0));
        assertEquals(LARGEST, CorvalithSize.random(() -> 1), 1e-5);
        assertEquals(1, scale(ORDINARY));
    }
}
