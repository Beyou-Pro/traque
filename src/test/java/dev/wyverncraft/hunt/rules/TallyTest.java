package dev.wyverncraft.hunt.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TallyTest {
    @Test
    void theTallestStays() {
        assertEquals(new Tally(2, 6.4f), Tally.NONE.with(6.4f).with(5.2f));
        assertEquals(new Tally(3, 7), new Tally(2, 6.4f).with(7));
    }

    @Test
    void anOldHuntCountsOnce() {
        assertEquals(new Tally(2, 5.5f), Tally.UNCOUNTED.with(5.5f));
    }
}
