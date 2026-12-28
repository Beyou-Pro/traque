package dev.wyverncraft.net;

import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillTimers;
import dev.wyverncraft.combat.Aim;
import dev.wyverncraft.combat.rules.CombatAction;
import dev.wyverncraft.combat.rules.CombatState;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.combat.rules.Handling;
import dev.wyverncraft.combat.rules.Moveset;
import dev.wyverncraft.combat.rules.Stamina;
import dev.wyverncraft.combat.rules.Stance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Map;

import static dev.wyverncraft.net.Codecs.assertSurvives;

class AttackPacketsTest {
    @ParameterizedTest
    @EnumSource(CombatAction.class)
    void attackRequest(CombatAction action) {
        assertSurvives(AttackRequest.CODEC, new AttackRequest(action, -179.5f));
        assertSurvives(AttackRequest.CODEC, new AttackRequest(action, 12, true));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void attackAnswer(boolean accepted) {
        assertSurvives(AttackAnswer.CODEC, new AttackAnswer(accepted, state(Stance.ATTACKING, "mountainfall", 3, 0), -91.5f));
    }

    @Test
    void aimRequest() {
        assertSurvives(AimRequest.CODEC, new AimRequest(new Aim(123456, 4)));
        assertSurvives(AimRequest.CODEC, new AimRequest(Aim.NONE));
    }

    @Test
    void everyMoveChargeAndOpening() {
        for (int charge : new int[] {0, 1, 3, 4, 200}) {
            for (String attack : List.of("cleave", "heavy_cleave", "mountainfall", "sweep", "tackle", "late_tackle", "bound", "upswing", "kick")) {
                assertSurvives(CombatCodecs.STATE, state(Stance.ATTACKING, attack, charge, 0));
            }
        }
        for (String held : List.of("charge", "heavy_charge", "last_charge", "upswing_charge")) {
            assertSurvives(CombatCodecs.STATE, state(Stance.CHARGING, held, 0, 0));
        }
        for (int opening : new int[] {0, 1, 40}) {
            assertSurvives(CombatCodecs.STATE, state(Stance.GUARDING, "", 0, opening));
        }
    }

    @Test
    void whatTheAttackDid() {
        assertSurvives(CombatCodecs.STATE, state(Stance.ATTACKING, "cleave", 1, 0).withLanded());
        assertSurvives(CombatCodecs.STATE, state(Stance.ATTACKING, "cleave", 1, 0).withPower(true));
    }

    @Test
    void whatTheSkillsChange() {
        var handling = new Handling(12.5f, 10, 1.4f, 0.85f, 12, 26);
        assertSurvives(CombatCodecs.STATE, new CombatState(Stance.CHARGING, 7, new Stamina(40), true, GreatswordMoves.MOVES, "last_charge", 0, 0, true, handling));
        assertSurvives(CombatCodecs.STATE, new CombatState(Stance.ROLLING, 7, new Stamina(40), false, Moveset.NONE, "", 0, 0, false, handling));
        assertSurvives(SkillTimersChanged.CODEC, new SkillTimersChanged(new SkillTimers(Map.of(Condition.COUNTER, 600, Condition.LONG_CHAIN, 100, Condition.DODGE, 90), 5, 80, 40)));
        assertSurvives(SkillTimersChanged.CODEC, new SkillTimersChanged(SkillTimers.NONE));
    }

    @Test
    void impact() {
        assertSurvives(Impact.CODEC, new Impact(3));
        assertSurvives(Impact.CODEC, new Impact(0, "big_bang_1"));
    }

    @Test
    void guardHit() {
        assertSurvives(GuardHit.CODEC, new GuardHit(7, state(Stance.GUARDING, "", 0, 40)));
    }

    private static CombatState state(Stance stance, String move, int charge, int opening) {
        return new CombatState(stance, 7, new Stamina(42.5f), true, GreatswordMoves.MOVES, move, charge, opening, false, Handling.NORMAL);
    }
}
