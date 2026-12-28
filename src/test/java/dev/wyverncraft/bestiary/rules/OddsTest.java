package dev.wyverncraft.bestiary.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class OddsTest {
    private static int percent(int times, int tries) {
        var odds = new Odds();
        for (int i = 0; i < times; i++) {
            odds.found(1);
        }
        return odds.percent(tries);
    }

    @Test
    void whatWasTriedIsRounded() {
        assertEquals(60, percent(588, 1000));
        assertEquals(10, percent(104, 1000));
        assertEquals(4, percent(41, 1000));
    }

    @Test
    void onlyWhatAlwaysComesIsCertain() {
        assertEquals(100, percent(1000, 1000));
        assertEquals(99, percent(999, 1000));
        assertEquals(1, percent(1, 1000));
    }

    @Test
    void itKeepsTheFewestAndTheMost() {
        var odds = new Odds();
        odds.found(2);
        odds.found(1);
        odds.found(3);
        assertEquals(1, odds.least());
        assertEquals(3, odds.most());
    }
}
