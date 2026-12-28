package dev.wyverncraft.ailment.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GaugeTest {
    private static final Gauge.Limits LIMITS = new Gauge.Limits(40, 1.5f, 0.5f, 3);

    @Test
    void blowsAddUpUntilItGivesIn() {
        Gauge gauge = Gauge.EMPTY.add(39, LIMITS);
        assertFalse(gauge.isActive());
        assertTrue(gauge.add(1, LIMITS).isActive());
    }

    @Test
    void itLastsAndEachTimeIsHarder() {
        Gauge gauge = Gauge.EMPTY.add(40, LIMITS);
        assertEquals(gauge, gauge.add(100, LIMITS), "blows add nothing while it lasts");
        for (int i = 0; i < 3; i++) {
            assertTrue(gauge.isActive());
            gauge = gauge.tick(LIMITS);
        }
        assertFalse(gauge.isActive());
        assertEquals(60, gauge.threshold(LIMITS));
        assertFalse(gauge.add(59, LIMITS).isActive());
        assertTrue(gauge.add(60, LIMITS).isActive());
    }

    @Test
    void timeTakesBackAndStopsAtNothing() {
        Gauge gauge = Gauge.EMPTY.add(1, LIMITS).tick(LIMITS);
        assertEquals(0.5f, gauge.value());
        assertEquals(0, gauge.tick(LIMITS).tick(LIMITS).value());
    }
}
