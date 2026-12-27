package dev.wyverncraft.combat.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static dev.wyverncraft.combat.rules.CombatAction.*;
import static dev.wyverncraft.combat.rules.Stance.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HandlingTest {
    private static final CombatState DRAWN_STATE = new CombatState(DRAWN, 20, Stamina.FULL, true);

    private static Handling charging(float time) {
        return new Handling(25, 5, 1, time, 16, 44);
    }

    private static CombatState ticks(CombatState state, int count) {
        for (int i = 0; i < count; i++) {
            state = CombatRules.tick(state);
        }
        return state;
    }

    /** Ticks until the stance ends. */
    private static int length(CombatState state) {
        var stance = state.stance();
        int ticks = 0;
        for (; state.stance() == stance; ticks++) {
            state = CombatRules.tick(state);
        }
        return ticks;
    }

    @ParameterizedTest
    @CsvSource({"1, 12, 24, 36", "0.95, 12, 23, 35", "0.9, 11, 22, 33", "0.85, 11, 21, 31"})
    void eachLevelOfAChargeComesSooner(float time, int first, int second, int third) {
        var state = CombatRules.tryStart(DRAWN_STATE, PRIMARY, charging(time));
        int[] from = {first, second, third};
        for (int level = 1; level <= 3; level++) {
            assertEquals(level - 1, Attacks.chargeLevel(ticks(state, from[level - 1] - 1)));
            assertEquals(level, Attacks.chargeLevel(ticks(state, from[level - 1])));
        }
        assertEquals(3, Attacks.chargeLevel(ticks(state, third + 12)));
        assertEquals(2, Attacks.chargeLevel(ticks(state, third + 13)), "held for too long");
        assertEquals(CLEAVING, ticks(state, Attacks.FORCED_RELEASE_TICKS).stance());
        assertEquals(3, CombatRules.tryStart(ticks(state, third), RELEASE, charging(1)).charge(), "as it was charged, whatever comes next");
    }

    @ParameterizedTest
    @CsvSource({"5, 6", "6, 7", "10, 11"})
    void theRollIsSafeForLonger(int safe, int last) {
        var state = CombatRules.tryStart(DRAWN_STATE, ROLL, new Handling(25, safe, 1, 1, 16, 44));
        for (int tick = 0; tick < CombatRules.ROLL_TICKS; tick++) {
            assertEquals(tick >= 2 && tick <= last, CombatRules.isInvulnerable(ticks(state, tick)), "tick " + tick);
        }
        assertEquals(12, length(state));
    }

    @Test
    void shorterMoves() {
        assertEquals(16, length(CombatRules.tryStart(DRAWN_STATE, SHEATHE)));
        assertEquals(12, length(CombatRules.tryStart(DRAWN_STATE, SHEATHE, new Handling(25, 5, 1, 1, 12, 44))));
        var fallen = CombatRules.knockDown(DRAWN_STATE, new Handling(25, 5, 1, 1, 16, 26));
        assertEquals(26, length(fallen));
        assertEquals(10, fallen.handling().fall(10));
        assertEquals(27, fallen.handling().fall(18), 1e-4);
        assertEquals(44, fallen.handling().fall(26), 1e-4);
        assertEquals(30, Handling.NORMAL.fall(30));
    }

    /** What is worn changes nothing to the move that has begun. */
    @Test
    void aMoveKeepsWhatItBeganWith() {
        var state = ticks(CombatRules.tryStart(DRAWN_STATE, PRIMARY, charging(0.85f)), 20);
        assertEquals(charging(0.85f), state.handling());
        assertEquals(Handling.NORMAL, ticks(CombatRules.tryStart(DRAWN_STATE, SHEATHE, charging(0.85f)), 16).handling());
    }

    @Test
    void onlyTheFirstAttackIsPartOfDrawing() {
        var drawn = ticks(CombatRules.tryStart(CombatState.INITIAL, DRAW), CombatRules.DRAW_TICKS);
        assertEquals(DRAWN, drawn.stance());
        var charge = CombatRules.tryStart(ticks(drawn, CombatRules.FRESH_TICKS), PRIMARY);
        assertTrue(charge.fresh());
        assertFalse(CombatRules.tryStart(ticks(drawn, CombatRules.FRESH_TICKS + 1), PRIMARY).fresh(), "too late");
        var cleave = CombatRules.tryStart(ticks(charge, 36), RELEASE);
        assertTrue(cleave.fresh() && ticks(cleave, 6).fresh());
        assertFalse(CombatRules.tryStart(ticks(cleave, 20), PRIMARY).fresh(), "the second attack");
        assertFalse(CombatRules.tryStart(charge, SECONDARY).fresh(), "a tackle out of the charge");
        assertTrue(CombatRules.tryStart(drawn, SECONDARY).fresh());
        assertTrue(CombatRules.tryStart(ticks(charge, 2), BOTH).fresh(), "still the same press");
        assertFalse(ticks(CombatRules.tryStart(drawn, ROLL), CombatRules.ROLL_TICKS).fresh(), "rolled first");
        assertFalse(CombatRules.tryStart(DRAWN_STATE, PRIMARY).fresh());
    }
}
