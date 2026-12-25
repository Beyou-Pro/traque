package dev.traque.combat.rules;

import static dev.traque.combat.rules.CombatAction.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Expected numbers are written out here, never read from the constants in CombatRules and Attacks. */
class CombatRulesTest {
    private static final Set<Stance> ATTACKS = EnumSet.range(Stance.CLEAVING, Stance.RISING);
    private static final Set<Stance> RESTING = EnumSet.of(Stance.SHEATHED, Stance.DRAWN);

    /** Every stance at tick 0 with every action, in the order of CombatAction: the stance it starts, - if refused. */
    @ParameterizedTest
    @CsvSource({
        // from,    DRAW,    SHEATHE,   ROLL,    PRIMARY,  RELEASE,  SECONDARY, BOTH
        "SHEATHED,  DRAWING, -,         ROLLING, -,        -,        -,         -",
        "DRAWING,   -,       -,         -,       -,        -,        -,         -",
        "DRAWN,     -,       SHEATHING, ROLLING, CHARGING, -,        SWEEPING,  COILING",
        "SHEATHING, -,       -,         ROLLING, -,        -,        -,         -",
        "ROLLING,   -,       -,         -,       -,        -,        -,         -",
        "CHARGING,  -,       -,         ROLLING, -,        CLEAVING, TACKLING,  COILING",
        "CLEAVING,  -,       -,         -,       -,        -,        -,         COILING",
        "SWEEPING,  -,       -,         -,       -,        -,        -,         COILING",
        "TACKLING,  -,       -,         -,       -,        -,        -,         COILING",
        "LEAPING,   -,       -,         -,       -,        -,        -,         COILING",
        "COILING,   -,       -,         ROLLING, -,        RISING,   -,         -",
        "RISING,    -,       -,         -,       -,        -,        -,         -",
    })
    void everyStanceWithEveryAction(ArgumentsAccessor row) {
        assertEquals(List.of(DRAW, SHEATHE, ROLL, PRIMARY, RELEASE, SECONDARY, BOTH),
                List.of(CombatAction.values()));
        Stance from = row.get(0, Stance.class);
        for (CombatAction action : CombatAction.values()) {
            check(enter(from), action, row.getString(action.ordinal() + 1));
        }
    }

    /** An attack accepts exactly the same actions from its cancel tick to its last one, and none before. */
    @ParameterizedTest
    @CsvSource({
        "CLEAVING, 0, 14, 26, SWEEPING",
        "CLEAVING, 1, 18, 30, SWEEPING",
        "CLEAVING, 2, 34, 48, SWEEPING",
        "SWEEPING, 0, 11, 18, TACKLING",
        "TACKLING, 1, 10, 18, LEAPING",
        "LEAPING,  0, 17, 26, SWEEPING",
        "RISING,   0, 15, 24, SWEEPING",
    })
    void attacksCanBeCutShortOnlyFromTheirCancelTick(
            Stance attack, int combo, int cancelFrom, int duration, String secondary) {
        boolean startedByOneClick = Set.of(Stance.CLEAVING, Stance.SWEEPING, Stance.TACKLING, Stance.LEAPING).contains(attack);
        CombatState start = new CombatState(attack, 0, 100, true, 0, combo);
        for (int tick = 0; tick < duration; tick++) {
            CombatState state = ticks(start, tick);
            assertEquals(attack, state.stance());
            boolean open = tick >= cancelFrom;
            check(state, DRAW, "-");
            check(state, SHEATHE, "-");
            check(state, ROLL, open ? "ROLLING" : "-");
            check(state, PRIMARY, open ? "CHARGING" : "-");
            check(state, RELEASE, "-");
            check(state, SECONDARY, open ? secondary : "-");
            check(state, BOTH, open || startedByOneClick && tick <= 3 ? "COILING" : "-");
        }
        assertEquals(new CombatState(Stance.DRAWN, 0, 100, true), ticks(start, duration));
    }

    @Test
    void chargingCanBeLeftAtAnyTime() {
        for (int tick = 0; tick < 70; tick++) {
            CombatState state = ticks(enter(Stance.CHARGING), tick);
            check(state, ROLL, "ROLLING");
            check(state, RELEASE, "CLEAVING");
            check(state, SECONDARY, "TACKLING");
            check(state, BOTH, tick <= 3 ? "COILING" : "-");
            check(state, PRIMARY, "-");
            check(state, SHEATHE, "-");
        }
    }

    private static void check(CombatState from, CombatAction action, String expected) {
        CombatState next = CombatRules.tryStart(from, action);
        String where = from + " " + action;
        if (expected.equals("-")) {
            assertSame(from, next, where);
            return;
        }
        Stance to = Stance.valueOf(expected);
        assertEquals(to, next.stance(), where);
        assertEquals(0, next.ticks(), where);
        assertEquals(from.stamina() - (action == ROLL ? 25 : 0), next.stamina(), where);
        boolean armed = to != Stance.SHEATHING && !(to == Stance.ROLLING && from.stance() == Stance.SHEATHED);
        assertEquals(armed, next.armed(), where);
        if (to != Stance.CLEAVING) {
            assertEquals(0, next.charge(), where);
        }
    }

    @Test
    void mainComboHasThreeStepsThenStartsOver() {
        CombatState state = enter(Stance.DRAWN);
        int[] cancelFrom = {14, 18, 34};
        for (int step : new int[] {0, 1, 2, 0, 1}) {
            state = CombatRules.tryStart(state, PRIMARY);
            assertEquals(new CombatState(Stance.CHARGING, 0, 100, true, 0, step), state);
            state = CombatRules.tryStart(ticks(state, 24), RELEASE);
            assertEquals(new CombatState(Stance.CLEAVING, 0, 100, true, 2, step), state);
            state = ticks(state, cancelFrom[step]);
        }
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 12", "11, 0, 12", "12, 1, 19", "24, 2, 28", "36, 3, 42", "49, 2, 28", "69, 2, 28"})
    void upswingIsChargedLikeACleave(int held, int charge, float damage) {
        CombatState coiling = ticks(enter(Stance.COILING), held);
        assertEquals(0, CombatRules.speedMultiplier(coiling));
        CombatState upswing = CombatRules.tryStart(coiling, RELEASE);
        assertEquals(new CombatState(Stance.RISING, 0, 100, true, charge, 0), upswing);
        assertEquals(damage, Attacks.damage(upswing));
    }

    @Test
    void upswingLeavesByItselfWhenHeldTooLong() {
        CombatState upswing = ticks(enter(Stance.COILING), 70);
        assertEquals(new CombatState(Stance.RISING, 0, 100, true, 2, 0), upswing);
    }

    @Test
    void mainComboIsLostOnceBackToDrawn() {
        CombatState last = ticks(enter(Stance.CLEAVING), 25);
        assertEquals(1, CombatRules.tryStart(last, PRIMARY).combo());
        CombatState drawn = CombatRules.tick(last);
        assertEquals(Stance.DRAWN, drawn.stance());
        assertEquals(0, CombatRules.tryStart(drawn, PRIMARY).combo());
    }

    @ParameterizedTest
    @EnumSource(names = {"SWEEPING", "LEAPING", "RISING"})
    void otherAttacksStartTheMainComboOver(Stance attack) {
        CombatState state = ticks(enter(attack), 17);
        assertEquals(0, CombatRules.tryStart(state, PRIMARY).combo());
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "1, 2", "2, 2"})
    void tackleOutOfAChargeMovesTheComboOneStepFurther(int charging, int next) {
        CombatState tackle = CombatRules.tryStart(
                new CombatState(Stance.CHARGING, 20, 100, true, 0, charging), SECONDARY);
        assertEquals(new CombatState(Stance.TACKLING, 0, 100, true, 0, next), tackle);
        assertEquals(new CombatState(Stance.CHARGING, 0, 100, true, 0, next),
                CombatRules.tryStart(ticks(tackle, 10), PRIMARY));
    }

    @Test
    void threeRightClicksThenOver() {
        CombatState state = enter(Stance.DRAWN);
        List<Stance> moves = new ArrayList<>();
        for (int wait : new int[] {11, 10, 17, 11, 10}) {
            state = CombatRules.tryStart(state, SECONDARY);
            moves.add(state.stance());
            state = ticks(state, wait);
        }
        assertEquals(List.of(Stance.SWEEPING, Stance.TACKLING, Stance.LEAPING, Stance.SWEEPING, Stance.TACKLING), moves);
    }

    @Test
    void upswingForgetsTheCombo() {
        CombatState charging = new CombatState(Stance.CHARGING, 3, 60, true, 0, 2);
        assertEquals(new CombatState(Stance.COILING, 0, 60, true), CombatRules.tryStart(charging, BOTH));
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "11, 0", "12, 1", "23, 1", "24, 2", "35, 2", "36, 3", "48, 3", "49, 2", "69, 2"})
    void releaseCarriesTheChargeUntilTheCleaveEnds(int heldTicks, int charge) {
        CombatState cleave = CombatRules.tryStart(ticks(enter(Stance.CHARGING), heldTicks), RELEASE);
        for (int tick = 0; tick < 26; tick++) {
            assertEquals(new CombatState(Stance.CLEAVING, tick, 100, true, charge, 0), cleave);
            cleave = CombatRules.tick(cleave);
        }
        assertEquals(new CombatState(Stance.DRAWN, 0, 100, true), cleave);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void chargeIsReleasedByItselfAtSeventyTicks(int combo) {
        CombatState before = ticks(new CombatState(Stance.CHARGING, 0, 100, true, 0, combo), 69);
        assertEquals(new CombatState(Stance.CHARGING, 69, 100, true, 0, combo), before);
        assertEquals(new CombatState(Stance.CLEAVING, 0, 100, true, 2, combo), CombatRules.tick(before));
    }

    @Test
    void staminaStandsStillWhileCharging() {
        CombatState charging = withStamina(enter(Stance.CHARGING), 40);
        for (int tick = 0; tick < 70; tick++) {
            assertEquals(Stance.CHARGING, charging.stance());
            charging = CombatRules.tick(charging);
            assertEquals(40, charging.stamina());
        }
        assertEquals(41.25f, CombatRules.tick(charging).stamina(), 0.001f);
    }

    @Test
    void onlyTheFirstHalfOfTheTackleIsBraced() {
        for (Stance stance : Stance.values()) {
            for (int tick = 0; tick < 18; tick++) {
                assertEquals(stance == Stance.TACKLING && tick <= 10,
                        CombatRules.isBraced(new CombatState(stance, tick, 100, true)), stance + " " + tick);
            }
        }
    }

    @ParameterizedTest
    @CsvSource({
        "SHEATHED,  DRAW,      8,  DRAWN",
        "DRAWN,     SHEATHE,   16, SHEATHED",
        "SHEATHED,  ROLL,      12, SHEATHED",
        "DRAWN,     ROLL,      12, DRAWN",
        "SHEATHING, ROLL,      12, DRAWN",
        "CHARGING,  ROLL,      12, DRAWN",
        "CHARGING,  RELEASE,   26, DRAWN",
        "DRAWN,     SECONDARY, 18, DRAWN",
        "CHARGING,  SECONDARY, 18, DRAWN",
        "COILING,   RELEASE,   24, DRAWN",
    })
    void stanceEndsExactlyOnTime(Stance from, CombatAction action, int duration, Stance end) {
        CombatState started = CombatRules.tryStart(enter(from), action);

        CombatState before = ticks(started, duration - 1);
        assertEquals(started.stance(), before.stance());
        assertEquals(duration - 1, before.ticks());

        CombatState after = CombatRules.tick(before);
        assertEquals(end, after.stance());
        assertEquals(0, after.ticks());
        assertEquals(end == Stance.DRAWN, after.armed());
    }

    @ParameterizedTest
    @EnumSource(names = {"SHEATHED", "DRAWN"})
    void restingStancesLastUntilAnAction(Stance stance) {
        CombatState later = ticks(enter(stance), 10_000);
        assertEquals(stance, later.stance());
        assertEquals(10_000, later.ticks());
    }

    @ParameterizedTest
    @EnumSource(names = {"SHEATHED", "DRAWN", "SHEATHING", "CHARGING"})
    void rollNeedsTwentyFiveStamina(Stance from) {
        CombatState tired = withStamina(enter(from), Math.nextDown(25f));
        assertSame(tired, CombatRules.tryStart(tired, ROLL));

        CombatState rolling = CombatRules.tryStart(withStamina(enter(from), 25), ROLL);
        assertEquals(Stance.ROLLING, rolling.stance());
        assertEquals(0, rolling.stamina());
    }

    @Test
    void drawAndSheatheNeedNoStamina() {
        assertEquals(new CombatState(Stance.DRAWING, 0, 0, true),
                CombatRules.tryStart(withStamina(enter(Stance.SHEATHED), 0), DRAW));
        assertEquals(new CombatState(Stance.SHEATHING, 0, 0, false),
                CombatRules.tryStart(withStamina(enter(Stance.DRAWN), 0), SHEATHE));
    }

    @ParameterizedTest
    @CsvSource({"0, false", "1, false", "2, true", "3, true", "4, true", "5, true", "6, true", "7, false", "11, false"})
    void rollIsInvulnerableFromTickTwoToSix(int tick, boolean safe) {
        assertEquals(safe, CombatRules.isInvulnerable(ticks(enter(Stance.ROLLING), tick)));
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = "ROLLING")
    void onlyRollingIsInvulnerable(Stance stance) {
        for (int tick = 0; tick < 70; tick++) {
            assertFalse(CombatRules.isInvulnerable(new CombatState(stance, tick, 100, false)));
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"SHEATHED", "DRAWN"})
    void emptyStaminaIsFullAfterEightyTicks(Stance stance) {
        CombatState empty = withStamina(enter(stance), 0);
        assertEquals(50, ticks(empty, 40).stamina(), 0.001f);
        assertTrue(ticks(empty, 79).stamina() < 100);
        assertEquals(100, ticks(empty, 80).stamina());
        assertEquals(100, ticks(empty, 81).stamina());
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = {"ROLLING", "CHARGING", "COILING"})
    void staminaRegeneratesInEveryOtherStance(Stance stance) {
        assertEquals(1.25f, CombatRules.tick(withStamina(enter(stance), 0)).stamina(), 0.001f);
    }

    @Test
    void staminaRegenerationPausesDuringTheWholeRoll() {
        CombatState rolling = CombatRules.tryStart(CombatState.INITIAL, ROLL);
        for (int i = 0; i < 12; i++) {
            rolling = CombatRules.tick(rolling);
            assertEquals(75, rolling.stamina());
        }
        assertTrue(CombatRules.tick(rolling).stamina() > 75);
    }

    @ParameterizedTest
    @ValueSource(floats = {99, 99.99f, 100})
    void staminaStopsAtTheMaximum(float stamina) {
        assertEquals(100, CombatRules.tick(withStamina(CombatState.INITIAL, stamina)).stamina());
    }

    @ParameterizedTest
    @EnumSource(Stance.class)
    void onlySheathedMovesAndActsFreely(Stance stance) {
        CombatState state = enter(stance);
        boolean rooted = ATTACKS.contains(stance) || Attacks.isCharging(state);
        assertEquals(rooted, CombatRules.isRooted(state));
        assertEquals(stance == Stance.SHEATHED ? 1 : rooted ? 0 : 0.6f, CombatRules.speedMultiplier(state));
        assertEquals(stance == Stance.SHEATHED, CombatRules.canSprint(state));
        assertEquals(stance == Stance.SHEATHED, CombatRules.canUseItems(state));
    }

    @Test
    void everyStateWithEveryAction() {
        for (Stance stance : Stance.values()) {
            for (int tick = 0; tick < 70; tick++) {
                for (float stamina : new float[] {0, 24.9f, 25, 99.5f, 100}) {
                    for (int steps = 0; steps < 12; steps++) {
                        boolean armed = stance != Stance.SHEATHED && stance != Stance.SHEATHING;
                        checkEveryAction(new CombatState(stance, tick, stamina, armed, steps % 4, steps / 4));
                    }
                }
            }
        }
    }

    private static void checkEveryAction(CombatState state) {
        for (CombatAction action : CombatAction.values()) {
            CombatState next = CombatRules.tryStart(state, action);
            // An equal copy would be sent to every client as a new stance.
            assertTrue(next == state || !next.equals(state), () -> state + " " + action);
            assertSound(next);
        }
        CombatState later = CombatRules.tick(state);
        assertSound(later);
        if (!RESTING.contains(state.stance())) {
            assertTrue(ticks(state, 70).stance() != state.stance(), state::toString);
        }
    }

    private static void assertSound(CombatState state) {
        assertTrue(state.stamina() >= 0 && state.stamina() <= 100, state::toString);
        assertTrue(state.combo() >= 0 && state.combo() <= 2, state::toString);
        assertTrue(state.charge() >= 0 && state.charge() <= 3, state::toString);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5})
    void randomInputNeverBreaksOrFreezesTheState(long seed) {
        Random random = new Random(seed);
        Set<Stance> seen = EnumSet.noneOf(Stance.class);
        CombatState state = CombatState.INITIAL;
        int busyTicks = 0;
        for (int step = 0; step < 100_000; step++) {
            CombatState next;
            // Frantic then patient, so that long charges happen too.
            if (random.nextInt(step % 2000 < 1000 ? 4 : 60) == 0) {
                next = CombatRules.tryStart(state, CombatAction.values()[random.nextInt(CombatAction.values().length)]);
                busyTicks = next == state ? busyTicks : 0;
            } else {
                next = CombatRules.tick(state);
                busyTicks = next.stance() == state.stance() ? busyTicks + 1 : 0;
            }
            state = next;
            String where = "seed " + seed + ", step " + step + ": " + state;
            assertSound(state);
            assertTrue(state.ticks() >= 0, where);
            assertTrue(RESTING.contains(state.stance())
                    || busyTicks < (Attacks.isCharging(state) ? 70 : 48), where);
            assertTrue(state.charge() == 0 || Set.of(Stance.CLEAVING, Stance.RISING).contains(state.stance()), where);
            assertTrue(state.combo() == 0
                    || Set.of(Stance.CHARGING, Stance.CLEAVING, Stance.TACKLING).contains(state.stance()), where);
            if (state.stance() != Stance.ROLLING) {
                boolean weaponOut = state.stance() != Stance.SHEATHED && state.stance() != Stance.SHEATHING;
                assertEquals(weaponOut, state.armed(), where);
            }
            seen.add(state.stance());
        }
        assertEquals(EnumSet.allOf(Stance.class), seen);
    }

    /** Reaches the stance through play, at tick 0 and with full stamina (except the cost of ROLLING). */
    private static CombatState enter(Stance stance) {
        return switch (stance) {
            case SHEATHED -> CombatState.INITIAL;
            case DRAWING -> CombatRules.tryStart(CombatState.INITIAL, DRAW);
            case DRAWN -> ticks(enter(Stance.DRAWING), 8);
            case SHEATHING -> CombatRules.tryStart(enter(Stance.DRAWN), SHEATHE);
            case ROLLING -> CombatRules.tryStart(CombatState.INITIAL, ROLL);
            case CHARGING -> CombatRules.tryStart(enter(Stance.DRAWN), PRIMARY);
            case CLEAVING -> CombatRules.tryStart(enter(Stance.CHARGING), RELEASE);
            case SWEEPING -> CombatRules.tryStart(enter(Stance.DRAWN), SECONDARY);
            case TACKLING -> CombatRules.tryStart(enter(Stance.CHARGING), SECONDARY);
            case LEAPING -> CombatRules.tryStart(ticks(enter(Stance.TACKLING), 10), SECONDARY);
            case COILING -> CombatRules.tryStart(enter(Stance.DRAWN), BOTH);
            case RISING -> CombatRules.tryStart(enter(Stance.COILING), RELEASE);
        };
    }

    private static CombatState ticks(CombatState state, int count) {
        for (int i = 0; i < count; i++) {
            state = CombatRules.tick(state);
        }
        return state;
    }

    private static CombatState withStamina(CombatState state, float stamina) {
        return new CombatState(state.stance(), state.ticks(), stamina, state.armed());
    }
}
