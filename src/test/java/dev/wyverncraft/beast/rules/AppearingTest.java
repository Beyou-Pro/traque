package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.Appearing.Moment;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class AppearingTest {
    @Test
    void theHourAndTheSkyMakeTheMoment() {
        assertEquals(Moment.CLEAR_DAY, Moment.of(0, false, false));
        assertEquals(Moment.CLEAR_DAY, Moment.of(12999, false, false));
        assertEquals(Moment.CLEAR_NIGHT, Moment.of(13000, false, false));
        assertEquals(Moment.CLEAR_NIGHT, Moment.of(5 * 24000 + 18000, false, true));
        assertEquals(Moment.CLEAR_DAY, Moment.of(23000, false, false));
        assertEquals(Moment.RAIN, Moment.of(18000, true, false));
        assertEquals(Moment.THUNDER, Moment.of(6000, true, true));
    }

    @Test
    void theChancesAreOutOfAHundred() {
        var chances = List.of(10f, 0f, 5f);
        assertEquals(0, Appearing.pick(chances, 0));
        assertEquals(0, Appearing.pick(chances, 0.0999));
        assertEquals(2, Appearing.pick(chances, 0.1));
        assertEquals(2, Appearing.pick(chances, 0.1499));
        assertEquals(-1, Appearing.pick(chances, 0.15));
        assertEquals(-1, Appearing.pick(chances, 0.9999));
        assertEquals(-1, Appearing.pick(List.of(), 0));
        assertEquals(-1, Appearing.pick(List.of(0f, -3f), 0));
        // Too much in all: always one, by halves.
        assertEquals(0, Appearing.pick(List.of(150f, 150f), 0.499));
        assertEquals(1, Appearing.pick(List.of(150f, 150f), 0.5));
        assertEquals(1, Appearing.pick(List.of(150f, 150f), 0.9999));
    }

    @Test
    void eachRegionHasItsNumber() {
        assertEquals(Appearing.region(0, 0), Appearing.region(255, 255));
        assertEquals(Appearing.region(-1, -256), Appearing.region(-256, -1));
        assertEquals(9, IntStream.rangeClosed(-1, 1).boxed().flatMap(x -> IntStream.rangeClosed(-1, 1).mapToObj(z -> Appearing.region(x * 256, z * 256)))
                .distinct().count());
    }

    @Test
    void itLeavesWhenForgottenAndStaysInItsTerritory() {
        assertFalse(Appearing.isForgotten(Appearing.FORGOTTEN_TICKS - 1, 0));
        assertTrue(Appearing.isForgotten(Appearing.FORGOTTEN_TICKS, 0));
        assertTrue(Appearing.isFlat(64, IntStream.of(62, 64, 66)));
        assertFalse(Appearing.isFlat(64, IntStream.of(64, 67)));
        assertTrue(Territory.isWithin(96, 0, Territory.LIMIT));
        assertFalse(Territory.isWithin(70, 70, Territory.LIMIT));
        assertTrue(Territory.HOME < Territory.PATROL && Territory.PATROL < Territory.LIMIT);
    }
}
