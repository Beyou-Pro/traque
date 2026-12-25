package dev.traque.net;

import dev.traque.combat.rules.CombatAction;
import dev.traque.combat.rules.CombatState;
import dev.traque.combat.rules.Stance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static dev.traque.net.Codecs.assertSurvives;

class AttackPacketsTest {
    @ParameterizedTest
    @EnumSource(CombatAction.class)
    void attackRequest(CombatAction action) {
        assertSurvives(AttackRequest.CODEC, new AttackRequest(action, -179.5f));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void attackAnswer(boolean accepted) {
        assertSurvives(AttackAnswer.CODEC, new AttackAnswer(accepted, new CombatState(Stance.CLEAVING, 7, 40, true, 3, 2)));
    }

    @Test
    void everyChargeAndCombo() {
        for (int charge = 0; charge <= 3; charge++) {
            for (int combo = 0; combo <= 2; combo++) {
                assertSurvives(CombatCodecs.STATE, new CombatState(Stance.CLEAVING, 7, 40, true, charge, combo));
            }
        }
    }

    @Test
    void impact() {
        assertSurvives(Impact.CODEC, new Impact(3));
    }
}
