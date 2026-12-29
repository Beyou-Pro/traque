package dev.wyverncraft.combat.rules;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static dev.wyverncraft.combat.rules.CombatAction.*;
import static dev.wyverncraft.combat.rules.Footing.*;
import static org.junit.jupiter.api.Assertions.*;

/** Everything that can follow everything with a hammer. */
class HammerMovesTest {
    private static final CombatState DRAWN = CombatState.INITIAL.withMoves(HammerMoves.MOVES).enter(Stance.DRAWN, true);
    private static final int LEVEL = 12;

    private static CombatState press(CombatState state, CombatAction action, Footing footing) {
        return CombatRules.tryStart(state, action, Handling.NORMAL, HammerMoves.MOVES, footing);
    }

    private static CombatState press(CombatState state, CombatAction action) {
        return press(state, action, STANDING);
    }

    /** As soon as something can follow it. */
    private static CombatState done(String attack, boolean landed) {
        CombatState state = DRAWN.begin(attack);
        state = state.at(state.attack().move().cancelFrom());
        return landed ? state.withLanded() : state;
    }

    private static CombatState charging(int level) {
        return DRAWN.begin("charge").at(level * LEVEL);
    }

    /** "-" when nothing begins. */
    @ParameterizedTest
    @CsvSource({
            // attack, A, B, CHARGE
            "swing, backswing, big_bang_1, charge",
            "backswing, overhead_smash_1, big_bang_1, charge",
            "side_smash, overhead_smash_2, big_bang_1, charge",
            "overhead_smash_1, overhead_smash_2, big_bang_1, charge",
            "overhead_smash_2, upswing, big_bang_1, charge",
            "upswing, -, big_bang_1, charge",
            "focus_strike, backswing, big_bang_1, charge",
            "big_bang_1, -, big_bang_2, -",
            "big_bang_2, -, big_bang_3, -",
            "big_bang_3, -, big_bang_4, -",
            "big_bang_4, -, big_bang_finisher, -",
            "big_bang_finisher, -, -, charge",
            "quick_side_blow, charged_follow_up, side_smash, charge",
            "charged_side_blow, charged_follow_up, side_smash, charge",
            "charged_follow_up, overhead_smash_1, big_bang_1, -",
            "charged_upswing, side_smash, big_bang_1, charge",
            "charged_brutal_upswing, side_smash, big_bang_1, charge",
            "spinning_side_smash, overhead_smash_2, big_bang_1, -",
            "spinning_follow_up, overhead_smash_1, big_bang_1, -",
            "jumping_smash, overhead_smash_2, -, -",
            "jumping_charge_1, charged_follow_up, -, -",
            "jumping_charge_2, charged_upswing, -, -",
            "jumping_charge_3, spinning_strong_upswing, -, -",
            "midair_spinning_bludgeon, overhead_smash_2, -, -"})
    void whatFollowsAnAttackThatLanded(String attack, String main, String special, String charge) {
        assertEquals(main, after(done(attack, true), SECONDARY));
        assertEquals(special, after(done(attack, true), SPECIAL));
        assertEquals(charge, after(done(attack, true), PRIMARY));
    }

    private static String after(CombatState state, CombatAction action) {
        CombatState next = press(state, action);
        return next == state ? "-" : next.move();
    }

    @ParameterizedTest
    @ValueSource(strings = {"charged_big_bang", "charged_brutal_big_bang", "spinning_swing", "spinning_strong_upswing"})
    void nothingFollowsTheBiggestOnes(String attack) {
        CombatState last = DRAWN.begin(attack).withLanded();
        last = last.at(last.attack().move().ticks() - 1);
        for (CombatAction action : new CombatAction[] {PRIMARY, SECONDARY, SPECIAL}) {
            assertSame(last, press(last, action));
        }
        assertEquals(Stance.DRAWN, CombatRules.tick(last).stance());
    }

    @ParameterizedTest
    @ValueSource(strings = {"big_bang_1", "big_bang_2", "big_bang_3", "big_bang_4"})
    void aMissedBigBangStopsTheChain(String attack) {
        CombatState missed = done(attack, false);
        assertSame(missed, press(missed, SPECIAL));
        assertEquals("charge", press(missed, PRIMARY).move());
    }

    @Test
    void whatBeginsWithTheWeaponOut() {
        assertEquals("overhead_smash_1", press(DRAWN, SECONDARY).move());
        assertEquals("side_smash", press(DRAWN, SECONDARY, MOVING).move());
        assertEquals("jumping_smash", press(DRAWN, SECONDARY, AIRBORNE).move());
        assertEquals("swing", press(DRAWN.withFresh(true), SECONDARY).move(), "just drawn");
        assertEquals("big_bang_1", press(DRAWN, SPECIAL).move());
        assertEquals("charge", press(DRAWN, PRIMARY).move());
        assertSame(DRAWN, press(DRAWN, GUARD));
    }

    @ParameterizedTest
    @CsvSource({"0, STANDING, quick_side_blow", "1, STANDING, charged_side_blow", "2, STANDING, charged_upswing", "3, STANDING, charged_big_bang",
            "0, MOVING, quick_side_blow", "1, MOVING, charged_side_blow", "2, MOVING, charged_upswing", "3, MOVING, spinning_bludgeon",
            "0, AIRBORNE, jumping_charge_1", "1, AIRBORNE, jumping_charge_1", "2, AIRBORNE, jumping_charge_2", "3, AIRBORNE, jumping_charge_3"})
    void whatAChargeReleases(int level, Footing footing, String attack) {
        assertEquals(attack, press(charging(level), RELEASE, footing).move());
    }

    @Test
    void aShortPressThatDrawsIsASwing() {
        CombatState charge = press(DRAWN.withFresh(true), PRIMARY);
        assertEquals("swing", press(charge.at(4), RELEASE).move());
        assertEquals("charged_upswing", press(charge.at(2 * LEVEL), RELEASE).move());
    }

    @Test
    void anEmptyStaminaReleasesTheChargeAtItsLevel() {
        CombatState state = charging(2).withStamina(new Stamina(1));
        state = CombatRules.tick(state, 1, STANDING);
        assertTrue(state.isCharging());
        state = CombatRules.tick(state, 1, STANDING);
        assertEquals("charged_upswing", state.move());
        assertEquals(0, state.stamina().current());
    }

    @Test
    void aChargeTakesStaminaAndLetsTheHunterWalk() {
        CombatState state = CombatRules.tick(charging(0));
        assertEquals(99.2f, state.stamina().current(), 1e-3);
        assertFalse(CombatRules.isRooted(state));
        assertEquals(0.85f, CombatRules.speedMultiplier(state));
    }

    @Test
    void thePowerIsGatheredOnce() {
        CombatState powerful = press(charging(1), SPECIAL);
        assertTrue(powerful.power() && powerful.isSameMove(charging(1)));
        assertEquals(LEVEL, powerful.ticks(), "the charge goes on");
        assertSame(powerful, press(powerful, SPECIAL));
        assertEquals("charged_side_blow", press(powerful, RELEASE).move());
        assertEquals("charged_brutal_upswing", press(powerful.at(2 * LEVEL), RELEASE).move());
        assertEquals("charged_brutal_big_bang", press(powerful.at(3 * LEVEL), RELEASE).move());
        assertEquals("spinning_bludgeon", press(powerful.at(3 * LEVEL), RELEASE, MOVING).move());
    }

    @Test
    void thePowerStaysUntilTheWeaponIsPutAwayOrTheHunterThrown() {
        CombatState drawn = DRAWN.withPower(true);
        assertTrue(press(drawn, SPECIAL).power());
        assertTrue(press(drawn, ROLL).power());
        assertFalse(press(drawn, SHEATHE).power());
        assertFalse(CombatRules.knockDown(drawn).power());
    }

    @ParameterizedTest
    @CsvSource({"4, spinning_side_smash", "9, spinning_side_smash", "10, spinning_follow_up", "25, spinning_follow_up", "26, spinning_strong_upswing",
            "41, spinning_strong_upswing"})
    void whatEndsTheSpinDependsOnTheTurn(int tick, String attack) {
        assertEquals(attack, press(DRAWN.begin("spinning_bludgeon").at(tick), SECONDARY).move());
    }

    @Test
    void theSpinHurtsOnceATurnThenEndsByItself() {
        CombatState spin = DRAWN.begin("spinning_bludgeon").withCharge(3);
        int rounds = 0;
        while (spin.move().equals("spinning_bludgeon")) {
            rounds += spin.attack().isRound(spin.ticks()) ? 1 : 0;
            assertSame(spin, press(spin, SPECIAL));
            spin = CombatRules.tick(spin);
        }
        assertEquals(5, rounds);
        assertEquals("spinning_swing", spin.move());
    }

    /** Two turns, then the blow on the ground: nothing but a roll leaves them. */
    @Test
    void theFocusAttackGoesOnOnlyFromAWound() {
        CombatState small = press(DRAWN, FOCUS);
        for (int tick = 0; tick < 38; tick++) {
            assertEquals("focus_strike", small.move());
            small = CombatRules.tick(small);
        }
        assertEquals(Stance.DRAWN, small.stance(), "without a wound it is over");
        CombatState state = press(DRAWN, FOCUS).at(21).withLanded();
        StringBuilder moves = new StringBuilder();
        for (int tick = 21; tick < 110; tick++) {
            if (state.ticks() == 0) {
                moves.append(tick).append(' ').append(state.move()).append(", ");
            }
            if (tick >= 26) {
                for (CombatAction action : new CombatAction[] {PRIMARY, SECONDARY, SPECIAL, FOCUS}) {
                    assertSame(state, press(state, action));
                }
                assertEquals(Stance.ROLLING, press(state, ROLL).stance());
            }
            state = CombatRules.tick(state);
        }
        assertEquals("26 focus_turn_1, 42 focus_turn_2, 56 focus_finish, ", moves.toString());
        assertEquals(Stance.DRAWN, state.stance());
    }

    @Test
    void theSlide() {
        CombatState slide = press(charging(1), SLIDE);
        assertTrue(slide.isSliding());
        assertEquals(LEVEL, slide.ticks(), "the same charge");
        assertEquals("jumping_charge_3", press(slide, SECONDARY).move());
        assertEquals("midair_spinning_bludgeon", press(slide, RELEASE).move());
        assertTrue(press(slide, SPECIAL).power() && press(slide, SPECIAL).isSliding());
        CombatState flat = CombatRules.stopSliding(press(slide, SPECIAL));
        assertEquals("charge", flat.move());
        assertTrue(flat.power() && flat.ticks() == LEVEL);
        assertSame(DRAWN, press(DRAWN, SLIDE));
    }

    @Test
    void aRollCutsWhatCanBeFollowed() {
        assertEquals(Stance.ROLLING, press(done("big_bang_2", true), ROLL).stance());
        assertEquals(Stance.ROLLING, press(charging(2), ROLL).stance());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{'attacks': {'a': {'ticks': 9, 'hits': [2, 3], 'path': 'falling', 'damage': 1, 'colour': 3}}}",
            "{'attacks': {'a': {'ticks': 9, 'hits': [2, 3], 'path': 'sideways', 'damage': 1}}}",
            "{'attacks': {'a': {'ticks': 9, 'hits': [2, 3], 'path': 'falling', 'damage': 1, 'after': {'primary': 'b'}}}}",
            "{'charges': {'c': {'button': 'primary', 'releases': 'c'}}}"})
    void aFileWithAMistakeIsRefused(String file) {
        assertThrows(RuntimeException.class, () -> MovesetFile.parse(JsonParser.parseString(file.replace('\'', '"')).getAsJsonObject()));
    }
}
