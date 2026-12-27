package dev.wyverncraft.dummy;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HitSeriesTest {
    @Test
    void addsUpHitsOverTheirDuration() {
        var series = new HitSeries();
        series.add(10, 100);
        series.add(36, 120);
        series.add(14, 160);
        assertEquals(60, series.total());
        assertEquals(3, series.hits());
        assertEquals(20, series.perSecond());
    }

    @Test
    void aSingleHitCountsForOneSecond() {
        var series = new HitSeries();
        series.add(36, 5);
        assertEquals(36, series.perSecond());
    }

    @Test
    void endsThreeSecondsAfterTheLastHit() {
        var series = new HitSeries();
        assertFalse(series.isOver(1000), "nothing to end");
        series.add(1, 10);
        series.add(1, 50);
        assertFalse(series.isOver(109));
        assertTrue(series.isOver(110));
    }

    @Test
    void hugeHitsDoNotOverflow() {
        var series = new HitSeries();
        series.add(Float.MAX_VALUE, 0);
        series.add(Float.MAX_VALUE, 1);
        assertEquals(2.0 * Float.MAX_VALUE, series.total());
    }

    @ParameterizedTest
    @CsvSource({"7, 7", "0.5, 0.5", "10.04, 10", "13.37, 13.4", "999999, 999999", "3.4028235E38, 3.4e+38"})
    void format(double damage, String text) {
        assertEquals(text, HitSeries.format(damage));
    }
}
