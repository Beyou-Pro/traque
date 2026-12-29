package dev.wyverncraft.combat.rules;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ComboStepTest {
    private static CombatState drawn(Moveset moves) {
        return CombatState.INITIAL.withMoves(moves).enter(Stance.DRAWN, true);
    }

    private static String tell(CombatState state, Footing footing) {
        return ComboStep.next(state, footing).stream().map(step -> step.button() + " " + step.way() + " "
                + (step.isPower() ? "power" : step.leads().stance() == Stance.GUARDING ? "guard" : step.leads().move())).collect(Collectors.joining(", "));
    }

    private static String tell(CombatState state) {
        return tell(state, Footing.STANDING);
    }

    @Test
    void whatBeginsWithEachWeapon() {
        assertEquals("PRIMARY HOLD charge, SECONDARY PRESS sweep, BOTH HOLD upswing_charge, GUARD HOLD guard, FOCUS PRESS focus_strike",
                tell(drawn(GreatswordMoves.MOVES)));
        assertEquals("PRIMARY HOLD charge, SECONDARY PRESS overhead_smash_1, SPECIAL PRESS big_bang_1, FOCUS PRESS focus_strike", tell(drawn(HammerMoves.MOVES)));
        assertEquals("PRIMARY HOLD charge, SECONDARY PRESS side_smash, SPECIAL PRESS big_bang_1, FOCUS PRESS focus_strike", tell(drawn(HammerMoves.MOVES), Footing.MOVING));
        assertEquals("", tell(CombatState.INITIAL));
    }

    /** From its first tick, but only ready once it can follow. */
    @Test
    void anAttackTellsWhatFollowsIt() {
        CombatState cleave = drawn(GreatswordMoves.MOVES).begin("cleave");
        assertTrue(tell(cleave).startsWith("PRIMARY HOLD heavy_charge, SECONDARY PRESS sweep"));
        assertFalse(ComboStep.next(cleave, Footing.STANDING).getFirst().ready());
        assertTrue(ComboStep.next(cleave.at(14), Footing.STANDING).getFirst().ready());
    }

    @Test
    void aBigBangGoesOnUntilItMissed() {
        CombatState first = drawn(HammerMoves.MOVES).begin("big_bang_1");
        assertEquals("SPECIAL PRESS big_bang_2", tell(first));
        assertEquals("PRIMARY HOLD charge", tell(first.at(13)));
        assertEquals("SPECIAL PRESS big_bang_2", tell(first.withLanded().at(13)));
    }

    @Test
    void aSpinTellsTheMoveOfTheMoment() {
        CombatState spin = drawn(HammerMoves.MOVES).begin("spinning_bludgeon");
        assertEquals(List.of("spinning_side_smash", "spinning_follow_up", "spinning_strong_upswing"), List.of(5, 15, 30).stream()
                .map(tick -> ComboStep.next(spin.at(tick), Footing.MOVING).getFirst().leads().move()).toList());
    }

    @Test
    void nothingFollowsSoItTellsWhatComesAfter() {
        List<ComboStep> steps = ComboStep.next(drawn(HammerMoves.MOVES).begin("charged_big_bang").at(20), Footing.STANDING);
        assertEquals(4, steps.size());
        assertTrue(steps.stream().noneMatch(ComboStep::ready));
    }

    @Test
    void aChargeTellsThisLevelAndTheNext() {
        CombatState charge = drawn(HammerMoves.MOVES).begin("charge");
        assertEquals("PRIMARY RELEASE charged_side_blow, PRIMARY KEEP charged_upswing, SPECIAL PRESS power, SLIDE PRESS sliding_charge", tell(charge.at(12)));
        assertEquals("PRIMARY RELEASE spinning_bludgeon, SPECIAL PRESS power, SLIDE PRESS sliding_charge", tell(charge.at(40), Footing.MOVING));
        assertEquals("PRIMARY RELEASE charged_brutal_big_bang, SLIDE PRESS sliding_charge", tell(charge.at(40).withPower(true)));
        assertEquals("PRIMARY RELEASE cleave, PRIMARY KEEP cleave, SECONDARY PRESS tackle", tell(drawn(GreatswordMoves.MOVES).begin("charge").at(12)));
    }

    @Test
    void aGuardTellsTheKickOrTheAnswer() {
        CombatState guard = drawn(GreatswordMoves.MOVES).enter(Stance.GUARDING, true);
        assertEquals("PRIMARY PRESS kick", tell(guard));
        assertEquals("PRIMARY HOLD last_charge", tell(guard.withOpening(20)));
    }
}
