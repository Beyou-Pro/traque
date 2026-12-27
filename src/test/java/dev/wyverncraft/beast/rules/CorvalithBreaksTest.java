package dev.wyverncraft.beast.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static dev.wyverncraft.beast.rules.CorvalithBreaks.strength;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CorvalithBreaksTest {
    @ParameterizedTest
    @EnumSource(value = BeastPart.class, mode = EnumSource.Mode.EXCLUDE, names = "BODY")
    void aPartBreaksOnceAndAlone(BeastPart part) {
        var breaks = new CorvalithBreaks();
        assertFalse(breaks.hurt(part, strength(part) - 1));
        assertFalse(breaks.isBroken(part));
        assertTrue(breaks.hurt(part, 5));
        assertFalse(breaks.hurt(part, 500), "it is already broken");
        for (BeastPart other : BeastPart.values()) {
            assertEquals(other == part, breaks.isBroken(other));
            assertEquals(other == part, CorvalithBreaks.isBroken(breaks.mask(), other));
        }
    }

    @Test
    void theBodyNeverBreaks() {
        var breaks = new CorvalithBreaks();
        assertFalse(breaks.hurt(BeastPart.BODY, 100000));
        assertEquals(0, breaks.mask());
    }

    /** A hunt can break everything, but only by aiming. */
    @Test
    void allThatBreaksTakesLessThanItsHealth() {
        float all = strength(BeastPart.HEAD) + strength(BeastPart.TAIL) + strength(BeastPart.LEFT_LEG) + strength(BeastPart.RIGHT_LEG);
        assertTrue(all > 300 && all < 500, "together " + all);
    }
}
