package dev.wyverncraft.beast;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BeastBreaksTest {
    @ParameterizedTest
    @ValueSource(strings = {"head", "left_leg", "right_leg", "tail"})
    void aPartBreaksOnceAndAlone(String name) {
        BeastPart part = CorvalithBody.SPECIES.part(name);
        var breaks = new BeastBreaks(CorvalithBody.SPECIES.parts());
        assertFalse(breaks.hurt(part, part.strength() - 1));
        assertFalse(breaks.isBroken(part));
        assertTrue(breaks.hurt(part, 5));
        assertFalse(breaks.hurt(part, 500), "it is already broken");
        for (BeastPart other : CorvalithBody.SPECIES.parts()) {
            assertEquals(other == part, breaks.isBroken(other));
            assertEquals(other == part, breaks.isBroken(breaks.mask(), other));
        }
    }

    @Test
    void theBodyNeverBreaks() {
        var breaks = new BeastBreaks(CorvalithBody.SPECIES.parts());
        assertFalse(breaks.hurt(CorvalithBody.BODY, 100000));
        assertEquals(0, breaks.mask());
    }

    /** A hunt can break everything, but only by aiming. */
    @Test
    void allThatBreaksTakesLessThanItsHealth() {
        float all = CorvalithBody.HEAD.strength() + CorvalithBody.TAIL.strength() + CorvalithBody.LEFT_LEG.strength() + CorvalithBody.RIGHT_LEG.strength();
        assertTrue(all > 300 && all < 500, "together " + all);
    }
}
