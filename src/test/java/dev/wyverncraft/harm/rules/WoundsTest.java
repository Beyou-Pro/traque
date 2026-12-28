package dev.wyverncraft.harm.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WoundsTest {
    @Test
    void threeClawsInTenSecondsOpenAWound() {
        Wounds two = Wounds.NONE.hit(100).hit(150);
        assertFalse(two.opens(false, 0));
        assertTrue(two.opens(true, 0), "two are enough in its fury");
        assertFalse(two.opens(true, 1), "one more for each broken paw");
        assertTrue(two.hit(299).opens(false, 0));
        assertFalse(two.hit(300).opens(false, 0), "the first one is too old");
    }

    @Test
    void itClosesByStayingStill() {
        Wounds wounds = Wounds.NONE;
        for (int i = 0; i < Wounds.CLOSES - 1; i++) {
            wounds = wounds.rest(true);
        }
        assertFalse(wounds.closes());
        assertTrue(wounds.rest(true).closes());
        assertFalse(wounds.rest(false).rest(true).closes(), "moving starts it again");
    }

    @Test
    void effortsMakeItWorse() {
        assertEquals(2 * Wounds.loss(false), Wounds.loss(true));
    }
}
