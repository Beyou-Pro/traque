package dev.traque.combat.rules;

import static dev.traque.combat.rules.CombatAction.DRAW;
import static dev.traque.combat.rules.CombatAction.ROLL;
import static dev.traque.combat.rules.CombatAction.SHEATHE;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Expected numbers come from docs/combat-contract.md, not from the constants in CombatRules. */
class CombatRulesTest {

    @ParameterizedTest
    @CsvSource({
        "SHEATHED,  DRAW,    DRAWING,   true,  100",
        "DRAWN,     SHEATHE, SHEATHING, false, 100",
        "SHEATHED,  ROLL,    ROLLING,   false, 75",
        "DRAWN,     ROLL,    ROLLING,   true,  75",
        "SHEATHING, ROLL,    ROLLING,   true,  75",
    })
    void allowedActionStartsItsStance(Stance from, CombatAction action, Stance to, boolean armed, float stamina) {
        assertEquals(new CombatState(to, 0, stamina, armed), CombatRules.tryStart(enter(from), action));
    }

    @ParameterizedTest
    @CsvSource({
        "SHEATHED,  SHEATHE",
        "DRAWING,   DRAW", "DRAWING,   SHEATHE", "DRAWING, ROLL",
        "DRAWN,     DRAW",
        "SHEATHING, DRAW", "SHEATHING, SHEATHE",
        "ROLLING,   DRAW", "ROLLING,   SHEATHE", "ROLLING, ROLL",
    })
    void otherActionsAreRefused(Stance from, CombatAction action) {
        CombatState state = enter(from);
        assertSame(state, CombatRules.tryStart(state, action));
    }

    @ParameterizedTest
    @CsvSource({
        "SHEATHED,  DRAW,    8,  DRAWN",
        "DRAWN,     SHEATHE, 16, SHEATHED",
        "SHEATHED,  ROLL,    12, SHEATHED",
        "DRAWN,     ROLL,    12, DRAWN",
        "SHEATHING, ROLL,    12, DRAWN",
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
    @EnumSource(names = {"SHEATHED", "DRAWN", "SHEATHING"})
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
        for (int tick = 0; tick < 8; tick++) {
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
    @EnumSource(names = {"DRAWING", "SHEATHING"})
    void staminaAlsoRegeneratesWhileDrawingAndSheathing(Stance stance) {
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
    @EnumSource
    void onlySheathedMovesAndActsFreely(Stance stance) {
        boolean free = stance == Stance.SHEATHED;
        CombatState state = enter(stance);
        assertEquals(free ? 1f : 0.6f, CombatRules.speedMultiplier(state));
        assertEquals(free, CombatRules.canSprint(state));
        assertEquals(free, CombatRules.canUseItems(state));
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5})
    void randomInputNeverBreaksOrFreezesTheState(long seed) {
        Random random = new Random(seed);
        Set<Stance> seen = EnumSet.noneOf(Stance.class);
        CombatState state = CombatState.INITIAL;
        int busyTicks = 0;
        for (int step = 0; step < 50_000; step++) {
            if (random.nextInt(4) == 0) {
                CombatAction action = CombatAction.values()[random.nextInt(3)];
                CombatState next = CombatRules.tryStart(state, action);
                if (next != state) {
                    busyTicks = 0;
                }
                state = next;
            } else {
                state = CombatRules.tick(state);
                busyTicks++;
            }
            String where = "seed " + seed + ", step " + step + ": " + state;
            assertTrue(state.stamina() >= 0 && state.stamina() <= 100, where);
            assertTrue(state.ticks() >= 0, where);
            boolean resting = state.stance() == Stance.SHEATHED || state.stance() == Stance.DRAWN;
            assertTrue(resting || busyTicks < 16, where);
            if (state.stance() != Stance.ROLLING) {
                boolean weaponOut = state.stance() == Stance.DRAWING || state.stance() == Stance.DRAWN;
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
