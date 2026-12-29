package dev.wyverncraft.beast;

import dev.wyverncraft.beast.BeastWounds.Change;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BeastWoundsTest {
    private static final BeastWounds.Limits LIMITS = new BeastWounds.Limits(60, 1.5f, 100, 40);
    private static final BeastPart HEAD = CorvalithBody.HEAD, BODY = CorvalithBody.BODY;

    private final BeastWounds wounds = new BeastWounds(CorvalithBody.SPECIES.parts());

    private void ticks(int count) {
        for (int i = 0; i < count; i++) {
            wounds.tick();
        }
    }

    @Test
    void aWoundOpensOnThePartThatTookEnough() {
        assertEquals(Change.NONE, wounds.hurt(HEAD, 59, LIMITS));
        assertEquals(Change.NONE, wounds.hurt(BODY, 59, LIMITS));
        assertEquals(0, wounds.mask());
        assertEquals(Change.OPENED, wounds.hurt(HEAD, 1, LIMITS));
        assertTrue(wounds.isOpen(HEAD) && !wounds.isOpen(BODY));
        assertEquals(1 << CorvalithBody.SPECIES.parts().indexOf(HEAD), wounds.mask());
    }

    @Test
    void thePartThatNeverBreaksCanHaveOne() {
        assertEquals(Change.OPENED, wounds.hurt(BODY, 60, LIMITS));
    }

    @Test
    void itClosesByItselfAndTheNextOneTakesMore() {
        wounds.hurt(HEAD, 60, LIMITS);
        ticks(99);
        assertTrue(wounds.isOpen(HEAD));
        ticks(1);
        assertFalse(wounds.isOpen(HEAD));
        assertEquals(Change.NONE, wounds.hurt(HEAD, 89, LIMITS));
        assertEquals(Change.OPENED, wounds.hurt(HEAD, 1, LIMITS));
    }

    @Test
    void tooManyOrdinaryBlowsCloseIt() {
        wounds.hurt(HEAD, 60, LIMITS);
        assertEquals(Change.NONE, wounds.hurt(HEAD, 39, LIMITS));
        ticks(5);
        assertTrue(wounds.isOpen(HEAD));
        assertEquals(Change.CLOSED, wounds.hurt(HEAD, 1, LIMITS));
        assertEquals(0, wounds.mask());
    }

    @Test
    void onlyOneFocusAttackHoldsIt() {
        wounds.hurt(HEAD, 60, LIMITS);
        assertTrue(wounds.isFree(HEAD));
        wounds.seize(HEAD, 20);
        assertTrue(wounds.isOpen(HEAD) && !wounds.isFree(HEAD));
        assertEquals(Change.NONE, wounds.hurt(HEAD, 1000, LIMITS), "the blows of the others do not close it");
        ticks(20);
        assertFalse(wounds.isOpen(HEAD), "nobody burst it");
    }

    @Test
    void itIsSaved() {
        wounds.hurt(HEAD, 60, LIMITS);
        wounds.hurt(HEAD, 30, LIMITS);
        wounds.hurt(BODY, 50, LIMITS);
        var read = new BeastWounds(CorvalithBody.SPECIES.parts());
        read.load(wounds.save());
        assertEquals(wounds.mask(), read.mask());
        assertEquals(Change.CLOSED, read.hurt(HEAD, 10, LIMITS));
        assertEquals(Change.OPENED, read.hurt(BODY, 10, LIMITS));
    }
}
