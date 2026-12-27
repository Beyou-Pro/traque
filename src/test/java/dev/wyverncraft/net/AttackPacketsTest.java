package dev.wyverncraft.net;

import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import static dev.wyverncraft.net.Codecs.assertSurvives;

class AttackPacketsTest {
    @ParameterizedTest
    @EnumSource(CombatAction.class)
    void attackRequest(CombatAction action) {
        assertSurvives(AttackRequest.CODEC, new AttackRequest(action, -179.5f));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void attackAnswer(boolean accepted) {
        assertSurvives(AttackAnswer.CODEC, new AttackAnswer(accepted, new CombatState(Stance.CLEAVING, 7, new Stamina(40), true, 3, 2, 0)));
    }

    @Test
    void everyChargeComboAndOpening() {
        for (int charge = 0; charge <= 3; charge++) {
            for (int combo = 0; combo <= 2; combo++) {
                for (int opening : new int[] {0, 1, 40}) {
                    assertSurvives(CombatCodecs.STATE,
                            new CombatState(Stance.GUARDING, 7, new Stamina(40), true, charge, combo, opening));
                }
            }
        }
    }

    @Test
    void impact() {
        assertSurvives(Impact.CODEC, new Impact(3));
    }

    @Test
    void guardHit() {
        assertSurvives(GuardHit.CODEC, new GuardHit(7, new CombatState(Stance.GUARDING, 3, new Stamina(42.5f), true, 0, 0, 40)));
    }
}
