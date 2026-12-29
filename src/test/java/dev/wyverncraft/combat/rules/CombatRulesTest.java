package dev.wyverncraft.combat.rules;

import static dev.wyverncraft.combat.rules.CombatAction.*;
import static dev.wyverncraft.combat.rules.States.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;
import dev.wyverncraft.damage.rules.PhysicalType;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.aggregator.ArgumentsAccessor;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Expected numbers are written out here, never read from the constants in CombatRules and GreatswordMoves. */
class CombatRulesTest {
    private static final Set<Stance> RESTING = EnumSet.of(Stance.SHEATHED, Stance.DRAWN, Stance.GUARDING);

    /** Everything a hunter with a greatsword can be doing. */
    static List<String> everything() {
        return Stream.of(Stream.of(Stance.values()).filter(stance -> stance != Stance.ATTACKING && stance != Stance.CHARGING).map(Stance::name),
                CHARGES.stream(), ATTACKS.stream()).flatMap(Function.identity()).toList();
    }

    /** Every stance and move at tick 0 with every action, in the order of CombatAction: what it starts, - if refused. */
    @ParameterizedTest
    @CsvSource({
        // from,           DRAW,    SHEATHE,   ROLL,    PRIMARY, RELEASE, SECONDARY, BOTH,           GUARD,    LOWER
        "SHEATHED,       DRAWING, -,         ROLLING, -,       -,       -,         -,              -,        -",
        "DRAWING,        -,       -,         -,       -,       -,       -,         -,              -,        -",
        "DRAWN,          -,       SHEATHING, ROLLING, charge,  -,       sweep,     upswing_charge, GUARDING, -",
        "SHEATHING,      -,       -,         ROLLING, -,       -,       -,         -,              -,        -",
        "ROLLING,        -,       -,         -,       -,       -,       -,         -,              -,        -",
        "DOWNED,         -,       -,         -,       -,       -,       -,         -,              -,        -",
        "charge,         -,       -,         ROLLING, -,       cleave,  tackle,    upswing_charge, -,        -",
        "cleave,         -,       -,         -,       -,       -,       -,         upswing_charge, -,        -",
        "sweep,          -,       -,         -,       -,       -,       -,         upswing_charge, -,        -",
        "tackle,         -,       -,         -,       -,       -,       -,         upswing_charge, -,        -",
        "bound,          -,       -,         -,       -,       -,       -,         upswing_charge, -,        -",
        "upswing_charge, -,       -,         ROLLING, -,       upswing, -,         -,              -,        -",
        "upswing,        -,       -,         -,       -,       -,       -,         -,              -,        -",
        "GUARDING,       -,       -,         ROLLING, kick,    -,       -,         -,              -,        -",
        "kick,           -,       -,         -,       -,       -,       -,         -,              -,        -",
    })
    void everyStanceWithEveryAction(ArgumentsAccessor row) {
        assertEquals(List.of(DRAW, SHEATHE, ROLL, PRIMARY, RELEASE, SECONDARY, BOTH, GUARD, LOWER, SPECIAL, SLIDE, FOCUS),
                List.of(CombatAction.values()));
        String from = row.getString(0);
        for (CombatAction action : CombatAction.values()) {
            check(enter(from), action, switch (action) {
                // Not for a greatsword.
                case SPECIAL, SLIDE -> "-";
                case FOCUS -> from.equals("DRAWN") ? "focus_strike" : "-";
                default -> row.getString(action.ordinal() + 1);
            });
        }
    }

    /** An attack accepts exactly the same actions from its cancel tick to its last one, and none before. */
    @ParameterizedTest
    @CsvSource({
        "cleave, 14, 26, sweep, heavy_charge",
        "heavy_cleave, 18, 30, sweep, last_charge",
        "mountainfall, 34, 48, sweep, charge",
        "sweep, 11, 18, tackle, charge",
        "tackle, 10, 18, bound, heavy_charge",
        "late_tackle, 10, 18, bound, last_charge",
        "bound, 17, 26, sweep, charge",
        "upswing, 15, 24, sweep, charge",
        "kick, 9, 14, sweep, charge",
        "focus_strike, 23, 34, sweep, charge",
    })
    void attacksCanBeCutShortOnlyFromTheirCancelTick(
            String attack, int cancelFrom, int duration, String secondary, String charge) {
        boolean startedByOneClick = !Set.of("upswing", "kick", "focus_strike").contains(attack);
        CombatState start = state(attack, 0);
        for (int tick = 0; tick < duration; tick++) {
            CombatState state = ticks(start, tick);
            assertEquals(attack, state.move());
            boolean open = tick >= cancelFrom;
            check(state, DRAW, "-");
            check(state, SHEATHE, "-");
            check(state, ROLL, open ? "ROLLING" : "-");
            check(state, PRIMARY, open ? charge : "-");
            check(state, RELEASE, "-");
            check(state, SECONDARY, open ? secondary : "-");
            check(state, BOTH, open || startedByOneClick && tick <= 3 ? "upswing_charge" : "-");
            check(state, GUARD, open ? "GUARDING" : "-");
            check(state, LOWER, "-");
        }
        assertEquals(state("DRAWN", 0), ticks(start, duration));
    }

    /** The big attack only follows the small one that met a wound. Then nothing but a roll leaves it. */
    @Test
    void theFocusAttackGoesOnOnlyFromAWound() {
        CombatState state = tryStart(enter("DRAWN"), FOCUS);
        assertEquals(state("DRAWN", 0), ticks(state, 34), "without a wound it is over");
        state = ticks(state, 13).withLanded();
        assertEquals("focus_strike", ticks(state, 9).move());
        state = ticks(state, 10);
        for (int tick = 0; tick < 57; tick++) {
            assertEquals("focus_finish", state.move());
            assertEquals(tick >= 4 && tick <= 43, state.isHitting(), "tick " + tick);
            assertEquals(tick >= 4 && tick <= 39 && tick % 5 == 4, state.attack().isRound(tick), "tick " + tick);
            assertEquals(tick >= 39, state.attack().isLastRound(tick), "tick " + tick);
            for (CombatAction action : CombatAction.values()) {
                check(state, action, action == ROLL ? "ROLLING" : "-");
            }
            state = ticks(state, 1);
        }
        assertEquals(state("DRAWN", 0), state);
    }

    @Test
    void chargingCanBeLeftAtAnyTime() {
        for (int tick = 0; tick < 70; tick++) {
            CombatState state = ticks(enter("charge"), tick);
            check(state, ROLL, "ROLLING");
            check(state, RELEASE, "cleave");
            check(state, SECONDARY, "tackle");
            check(state, BOTH, tick <= 3 ? "upswing_charge" : "-");
            check(state, PRIMARY, "-");
            check(state, SHEATHE, "-");
            check(state, GUARD, "-");
        }
    }

    private static void check(CombatState from, CombatAction action, String expected) {
        CombatState next = tryStart(from, action);
        String where = from + " " + action;
        if (expected.equals("-")) {
            assertSame(from, next, where);
            return;
        }
        assertEquals(expected, name(next), where);
        assertEquals(0, next.ticks(), where);
        assertEquals(from.stamina().current() - (action == ROLL ? 25 : 0), next.stamina().current(), where);
        boolean armed = !expected.equals("SHEATHING") && !(expected.equals("ROLLING") && from.stance() == Stance.SHEATHED);
        assertEquals(armed, next.armed(), where);
        if (!CLEAVES.contains(expected)) {
            assertEquals(0, next.charge(), where);
        }
    }

    @Test
    void mainComboHasThreeStepsThenStartsOver() {
        CombatState state = enter("DRAWN");
        int[] cancelFrom = {14, 18, 34};
        for (int step : new int[] {0, 1, 2, 0, 1}) {
            state = tryStart(state, PRIMARY);
            assertEquals(state(CHARGES.get(step), 0), state);
            state = tryStart(ticks(state, 24), RELEASE);
            assertEquals(state(CLEAVES.get(step), 0, 100, 2, 0), state);
            state = ticks(state, cancelFrom[step]);
        }
    }

    @ParameterizedTest
    @CsvSource({"0, 0, 12", "11, 0, 12", "12, 1, 19", "24, 2, 28", "36, 3, 42", "49, 2, 28", "69, 2, 28"})
    void upswingIsChargedLikeACleave(int held, int charge, float damage) {
        CombatState coiling = ticks(enter("upswing_charge"), held);
        assertEquals(0, CombatRules.speedMultiplier(coiling));
        CombatState upswing = tryStart(coiling, RELEASE);
        assertEquals(state("upswing", 0, 100, charge, 0), upswing);
        assertEquals(damage, upswing.attack().blow(PhysicalType.SEVERING, charge).motion() * 50, 1e-4);
    }

    @Test
    void upswingLeavesByItselfWhenHeldTooLong() {
        CombatState upswing = ticks(enter("upswing_charge"), 70);
        assertEquals(state("upswing", 0, 100, 2, 0), upswing);
    }

    @Test
    void mainComboIsLostOnceBackToDrawn() {
        CombatState last = ticks(enter("cleave"), 25);
        assertEquals("heavy_charge", tryStart(last, PRIMARY).move());
        CombatState drawn = CombatRules.tick(last);
        assertEquals(Stance.DRAWN, drawn.stance());
        assertEquals("charge", tryStart(drawn, PRIMARY).move());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sweep", "bound", "upswing", "kick"})
    void otherAttacksStartTheMainComboOver(String attack) {
        CombatState state = ticks(enter(attack), 17);
        assertEquals("charge", tryStart(state, PRIMARY).move());
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "1, 2", "2, 2"})
    void tackleOutOfAChargeMovesTheComboOneStepFurther(int charging, int next) {
        CombatState tackle = tryStart(state(CHARGES.get(charging), 20), SECONDARY);
        assertEquals(state(next == 1 ? "tackle" : "late_tackle", 0), tackle);
        assertEquals(state(CHARGES.get(next), 0), tryStart(ticks(tackle, 10), PRIMARY));
    }

    @Test
    void threeRightClicksThenOver() {
        CombatState state = enter("DRAWN");
        List<String> moves = new ArrayList<>();
        for (int wait : new int[] {11, 10, 17, 11, 10}) {
            state = tryStart(state, SECONDARY);
            moves.add(state.move());
            state = ticks(state, wait);
        }
        assertEquals(List.of("sweep", "tackle", "bound", "sweep", "tackle"), moves);
    }

    @Test
    void upswingForgetsTheCombo() {
        CombatState charging = state("last_charge", 3, 60, 0, 0);
        assertEquals(state("upswing_charge", 0, 60, 0, 0), tryStart(charging, BOTH));
    }

    @ParameterizedTest
    @CsvSource({"0, 0", "11, 0", "12, 1", "23, 1", "24, 2", "35, 2", "36, 3", "48, 3", "49, 2", "69, 2"})
    void releaseCarriesTheChargeUntilTheCleaveEnds(int heldTicks, int charge) {
        CombatState cleave = tryStart(ticks(enter("charge"), heldTicks), RELEASE);
        for (int tick = 0; tick < 26; tick++) {
            assertEquals(state("cleave", tick, 100, charge, 0), cleave);
            cleave = CombatRules.tick(cleave);
        }
        assertEquals(state("DRAWN", 0), cleave);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    void chargeIsReleasedByItselfAtSeventyTicks(int combo) {
        CombatState before = ticks(state(CHARGES.get(combo), 0), 69);
        assertEquals(state(CHARGES.get(combo), 69), before);
        assertEquals(state(CLEAVES.get(combo), 0, 100, 2, 0), CombatRules.tick(before));
    }

    @Test
    void staminaStandsStillWhileCharging() {
        CombatState charging = enter("charge").withStamina(new Stamina(40));
        for (int tick = 0; tick < 70; tick++) {
            assertEquals(Stance.CHARGING, charging.stance());
            charging = CombatRules.tick(charging);
            assertEquals(40, charging.stamina().current());
        }
        assertEquals(41.25f, CombatRules.tick(charging).stamina().current(), 0.001f);
    }

    @Test
    void staminaStandsStillWhileGuarding() {
        assertEquals(40, ticks(enter("GUARDING").withStamina(new Stamina(40)), 200).stamina().current());
    }

    @Test
    void guardLowersFromTickTen() {
        CombatState guard = enter("GUARDING");
        assertSame(guard, tryStart(guard, LOWER));
        CombatState early = ticks(guard, 9);
        assertSame(early, tryStart(early, LOWER));
        assertEquals(state("DRAWN", 0), tryStart(ticks(guard, 10), LOWER));
        check(ticks(guard, 500), LOWER, "DRAWN");
    }

    @ParameterizedTest
    @ValueSource(floats = {10, 25, 40})
    void guardCostsTheStaminaOfItsReaction(float cost) {
        CombatState guard = ticks(enter("GUARDING"), 5);
        assertEquals(new CombatRules.Block(guard.withStamina(new Stamina(100 - cost, 100, 100, 20)), true, false),
                CombatRules.block(guard, cost));
        // The last drop of stamina still holds.
        assertEquals(new CombatRules.Block(guard.withStamina(new Stamina(0, 100, 100, 20)), true, false),
                CombatRules.block(guard.withStamina(new Stamina(cost)), cost));
    }

    @Test
    void aBlowAlreadyPaidCostsNothing() {
        CombatState guard = ticks(enter("GUARDING"), 5).withStamina(new Stamina(0));
        assertEquals(new CombatRules.Block(guard, true, false), CombatRules.block(guard, 0));
    }

    @Test
    void guardFallsWithoutEnoughStamina() {
        CombatState tired = ticks(enter("GUARDING"), 5).withStamina(new Stamina(Math.nextDown(25f)));
        assertEquals(new CombatRules.Block(state("DRAWN", 0, new Stamina(0, 100, 100, 20), 0, 0), false, false),
                CombatRules.block(tired, 25));
    }

    @ParameterizedTest
    @CsvSource({"0, true", "4, true", "5, false", "6, false"})
    void guardIsPerfectDuringItsFirstFiveTicks(int tick, boolean perfect) {
        CombatState guard = ticks(enter("GUARDING"), tick);
        assertEquals(perfect, CombatRules.isPerfect(tick));
        CombatRules.Block block = CombatRules.block(guard, 10);
        assertTrue(block.held());
        assertEquals(perfect, block.perfect());
        assertEquals(90, block.state().stamina().current());
        assertEquals(perfect ? 40 : 0, block.state().opening());
        assertEquals(tick, block.state().ticks());
    }

    @Test
    void perfectGuardHoldsWithoutStamina() {
        assertEquals(new CombatRules.Block(
                state("GUARDING", 0, new Stamina(0, 100, 100, 20), 0, 40), true, true),
                CombatRules.block(enter("GUARDING").withStamina(new Stamina(3)), 10));
    }

    @Test
    void openingTurnsTheKickIntoTheLastCleaveForFortyTicks() {
        CombatState guard = perfectGuard();
        assertEquals(state("last_charge", 0, guard.stamina(), 0, 0), tryStart(guard, PRIMARY));
        assertEquals(state("last_charge", 0, 90, 0, 0),
                tryStart(ticks(guard, 39), PRIMARY));
        check(ticks(guard, 40), PRIMARY, "kick");
    }

    @Test
    void openingKeepsRunningOnceTheGuardIsLowered() {
        CombatState drawn = tryStart(ticks(perfectGuard(), 10), LOWER);
        assertEquals(state("DRAWN", 0, new Stamina(90, 100, 100, 10), 0, 30), drawn);
        assertEquals("last_charge", tryStart(ticks(drawn, 29), PRIMARY).move());
        assertEquals("charge", tryStart(ticks(drawn, 30), PRIMARY).move());
        assertEquals(29, tryStart(ticks(drawn, 1), GUARD).opening());
    }

    @Test
    void openingIsUsedOnce() {
        CombatState cleave = tryStart(tryStart(perfectGuard(), PRIMARY), RELEASE);
        assertEquals("mountainfall", cleave.move());
        assertEquals(state("charge", 0, new Stamina(100), 0, 0),
                tryStart(ticks(cleave, 34), PRIMARY));
    }

    @Test
    void openingIsLostByDoingSomethingElse() {
        CombatState guard = perfectGuard();
        CombatState drawn = tryStart(ticks(guard, 10), LOWER);
        assertEquals(0, tryStart(guard, ROLL).opening());
        for (CombatAction action : List.of(ROLL, SHEATHE, SECONDARY, BOTH)) {
            CombatState next = tryStart(drawn, action);
            assertNotSame(drawn, next);
            assertEquals(0, next.opening(), action.name());
        }
        assertEquals(0, CombatRules.block(ticks(guard, 5).withStamina(new Stamina(0)), 10).state().opening());
    }

    @Test
    void anOrdinaryBlockKeepsTheOpening() {
        assertEquals(35, CombatRules.block(ticks(perfectGuard(), 5), 10).state().opening());
    }

    @Test
    void onlyTheFirstHalfOfTheTackleIsBraced() {
        for (String name : everything()) {
            for (int tick = 0; tick < 18; tick++) {
                assertEquals(name.endsWith("tackle") && tick <= 10, CombatRules.isBraced(state(name, tick)), name + " " + tick);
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
        "charge,  ROLL,      12, DRAWN",
        "GUARDING,  ROLL,      12, DRAWN",
        "charge,  RELEASE,   26, DRAWN",
        "DRAWN,     SECONDARY, 18, DRAWN",
        "charge,  SECONDARY, 18, DRAWN",
        "upswing_charge,   RELEASE,   24, DRAWN",
        "GUARDING,  PRIMARY,   14, DRAWN",
    })
    void stanceEndsExactlyOnTime(String from, CombatAction action, int duration, Stance end) {
        CombatState started = tryStart(enter(from), action);

        CombatState before = ticks(started, duration - 1);
        assertEquals(started.stance(), before.stance());
        assertEquals(duration - 1, before.ticks());

        CombatState after = CombatRules.tick(before);
        assertEquals(end, after.stance());
        assertEquals(0, after.ticks());
        assertEquals(end == Stance.DRAWN, after.armed());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHEATHED", "DRAWN", "GUARDING"})
    void restingStancesLastUntilAnAction(String stance) {
        CombatState later = ticks(enter(stance), 10_000);
        assertEquals(stance, name(later));
        assertEquals(10_000, later.ticks());
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHEATHED", "DRAWN", "SHEATHING", "charge", "GUARDING"})
    void rollNeedsTwentyFiveStamina(String from) {
        CombatState tired = enter(from).withStamina(new Stamina(Math.nextDown(25f)));
        assertSame(tired, tryStart(tired, ROLL));

        CombatState rolling = tryStart(enter(from).withStamina(new Stamina(25)), ROLL);
        assertEquals(Stance.ROLLING, rolling.stance());
        assertEquals(0, rolling.stamina().current());
    }

    @Test
    void drawAndSheatheNeedNoStamina() {
        assertEquals(state("DRAWING", 0, new Stamina(0), 0, 0).withFresh(true),
                tryStart(enter("SHEATHED").withStamina(new Stamina(0)), DRAW));
        assertEquals(state("SHEATHING", 0, 0, 0, 0),
                tryStart(enter("DRAWN").withStamina(new Stamina(0)), SHEATHE));
    }

    @ParameterizedTest
    @CsvSource({"0, false", "1, false", "2, true", "3, true", "4, true", "5, true", "6, true", "7, false", "11, false"})
    void rollIsInvulnerableFromTickTwoToSix(int tick, boolean safe) {
        assertEquals(safe, CombatRules.isInvulnerable(ticks(enter("ROLLING"), tick)));
    }

    @ParameterizedTest
    @MethodSource("everything")
    void theOthersAreNotInvulnerable(String name) {
        Assumptions.assumeFalse(Set.of("ROLLING", "DOWNED").contains(name));
        for (int tick = 0; tick < 70; tick++) {
            assertFalse(CombatRules.isInvulnerable(state(name, tick)));
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHEATHED", "DRAWN"})
    void emptyStaminaIsFullAfterEightyTicks(String stance) {
        CombatState empty = enter(stance).withStamina(new Stamina(0));
        assertEquals(50, ticks(empty, 40).stamina().current(), 0.001f);
        assertTrue(ticks(empty, 79).stamina().current() < 100);
        assertEquals(100, ticks(empty, 80).stamina().current());
        assertEquals(100, ticks(empty, 81).stamina().current());
    }

    @ParameterizedTest
    @MethodSource("everything")
    void staminaRegeneratesInEveryOtherStance(String name) {
        Assumptions.assumeFalse(CHARGES.contains(name) || name.equals("GUARDING"));
        assertEquals(1.25f, CombatRules.tick(enter(name).withStamina(new Stamina(0))).stamina().current(), 0.001f);
    }

    @Test
    void staminaWaitsTwentyTicksAfterTheRollBegan() {
        CombatState state = tryStart(CombatState.INITIAL, ROLL);
        for (int i = 0; i < 20; i++) {
            state = CombatRules.tick(state);
            assertEquals(75, state.stamina().current());
        }
        assertEquals(76.25f, CombatRules.tick(state).stamina().current());
        assertEquals(100, ticks(state, 20).stamina().current());
    }

    /** A skill changes the pace, never the wait. */
    @ParameterizedTest
    @CsvSource({"1.1, 1.375", "1.3, 1.625", "1.5, 1.875"})
    void staminaComesBackFaster(float refill, float eachTick) {
        CombatState state = tryStart(CombatState.INITIAL, ROLL);
        for (int i = 0; i < 20; i++) {
            state = CombatRules.tick(state, refill);
            assertEquals(75, state.stamina().current());
        }
        assertEquals(75 + eachTick, CombatRules.tick(state, refill).stamina().current(), 1e-4);
    }

    @Test
    void aCheaperRoll() {
        CombatState tired = CombatState.INITIAL.withStamina(new Stamina(12.5f));
        assertSame(tired, tryStart(tired, ROLL));
        assertEquals(0, CombatRules.tryStart(tired, ROLL, new Handling(12.5f, 5, 1, 1, 16, 44), Moveset.NONE).stamina().current());
        assertSame(tired, CombatRules.tryStart(tired, ROLL, new Handling(12.6f, 5, 1, 1, 16, 44), Moveset.NONE));
    }

    @ParameterizedTest
    @ValueSource(floats = {99, 99.99f, 100})
    void staminaStopsAtTheMaximum(float stamina) {
        assertEquals(100, CombatRules.tick(CombatState.INITIAL.withStamina(new Stamina(stamina))).stamina().current());
    }

    @ParameterizedTest
    @MethodSource("everything")
    void onlySheathedMovesAndActsFreely(String name) {
        CombatState state = enter(name);
        Stance stance = state.stance();
        boolean rooted = ATTACKS.contains(name) || CHARGES.contains(name) || stance == Stance.GUARDING || stance == Stance.DOWNED;
        assertEquals(rooted, CombatRules.isRooted(state));
        assertEquals(stance == Stance.SHEATHED ? 1 : rooted ? 0 : 0.6f, CombatRules.speedMultiplier(state));
        assertEquals(stance == Stance.SHEATHED, CombatRules.canSprint(state));
        assertEquals(stance == Stance.SHEATHED, CombatRules.canUseItems(state));
        boolean keepsPlace = stance == Stance.ROLLING || stance == Stance.DOWNED;
        assertEquals(keepsPlace ? state.armed() : stance != Stance.SHEATHED, CombatRules.isWeaponOut(state));
        if (keepsPlace) {
            assertTrue(CombatRules.isWeaponOut(state(name, 0)));
            assertFalse(CombatRules.isWeaponOut(state(name, 0).enter(stance, false)));
        }
    }

    /** Nothing can be done on the ground, and the weapon ends where it was. */
    @ParameterizedTest
    @MethodSource("everything")
    void heavyBlowsThrowFromEveryStance(String name) {
        CombatState before = enter(name).withStamina(new Stamina(40));
        CombatState state = CombatRules.knockDown(before);
        assertEquals(before.enter(Stance.DOWNED, before.armed()), state);
        assertEquals(40, state.stamina().current());
        double thrown = 0;
        for (int tick = 0; tick < CombatRules.DOWNED_TICKS; tick++) {
            assertEquals(Stance.DOWNED, state.stance());
            assertTrue(CombatRules.isInvulnerable(state));
            for (CombatAction action : CombatAction.values()) {
                assertSame(state, tryStart(state, action));
            }
            thrown += CombatRules.thrown(state.ticks());
            state = CombatRules.tick(state);
        }
        assertEquals(before.armed() ? Stance.DRAWN : Stance.SHEATHED, state.stance());
        assertEquals(0, state.ticks());
        assertEquals(2.7, thrown, 1e-6);
    }

    @Test
    void everyStateWithEveryAction() {
        for (String name : everything()) {
            for (int tick = 0; tick < 70; tick++) {
                for (float stamina : new float[] {0, 24.9f, 25, 99.5f, 100}) {
                    for (int charge = 0; charge < 4; charge++) {
                        for (int opening : new int[] {0, 1, 40}) {
                            checkEveryAction(state(name, tick, stamina, charge, opening));
                        }
                    }
                }
            }
        }
    }

    private static void checkEveryAction(CombatState state) {
        for (CombatAction action : CombatAction.values()) {
            CombatState next = tryStart(state, action);
            // An equal copy would be sent to every client as a new stance.
            assertTrue(next == state || !next.equals(state), () -> state + " " + action);
            assertSound(next);
        }
        CombatState later = CombatRules.tick(state);
        assertSound(later);
        if (!RESTING.contains(state.stance())) {
            assertTrue(!name(ticks(state, 70)).equals(name(state)), state::toString);
        }
    }

    private static void assertSound(CombatState state) {
        assertTrue(state.stamina().current() >= 0 && state.stamina().current() <= 100, state::toString);
        assertTrue(state.charge() >= 0 && state.charge() <= 3, state::toString);
        assertTrue(state.opening() >= 0 && state.opening() <= 40, state::toString);
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5})
    void randomInputNeverBreaksOrFreezesTheState(long seed) {
        Random random = new Random(seed);
        Set<String> seen = new HashSet<>();
        CombatState state = CombatState.INITIAL;
        int busyTicks = 0;
        for (int step = 0; step < 100_000; step++) {
            CombatState next;
            // Frantic then patient, so that long charges happen too.
            if (random.nextInt(step % 2000 < 1000 ? 4 : 60) == 0) {
                next = tryStart(state, CombatAction.values()[random.nextInt(CombatAction.values().length)]);
                busyTicks = next == state ? busyTicks : 0;
            } else if (state.stance() == Stance.GUARDING && random.nextInt(8) == 0) {
                next = CombatRules.block(state, random.nextInt(41)).state();
            } else if (state.move().equals("focus_strike") && !state.landed() && random.nextInt(20) == 0) {
                next = state.withLanded();
            } else if (random.nextInt(300) == 0) {
                next = CombatRules.knockDown(state);
                busyTicks = 0;
            } else {
                next = CombatRules.tick(state);
                busyTicks = next.isSameMove(state) ? busyTicks + 1 : 0;
            }
            state = next;
            String where = "seed " + seed + ", step " + step + ": " + state;
            assertSound(state);
            assertTrue(state.ticks() >= 0, where);
            assertTrue(RESTING.contains(state.stance())
                    || busyTicks < (state.isCharging() ? 70 : 57), where);
            assertTrue(state.charge() == 0 || state.move().equals("upswing") || CLEAVES.contains(state.move()), where);
            assertTrue(state.opening() == 0
                    || Set.of(Stance.GUARDING, Stance.DRAWN).contains(state.stance()), where);
            if (state.stance() != Stance.ROLLING && state.stance() != Stance.DOWNED) {
                boolean weaponOut = state.stance() != Stance.SHEATHED && state.stance() != Stance.SHEATHING;
                assertEquals(weaponOut, state.armed(), where);
            }
            seen.add(name(state));
        }
        assertEquals(Set.copyOf(everything()), seen);
    }

    /** Reaches the stance or the move through play, at tick 0 and with full stamina (except the cost of ROLLING), long after the weapon was drawn. */
    private static CombatState enter(String name) {
        return switch (name) {
            case "SHEATHED" -> CombatState.INITIAL;
            case "DRAWING" -> tryStart(CombatState.INITIAL, DRAW);
            case "DRAWN" -> ticks(enter("DRAWING"), 8).withFresh(false);
            case "SHEATHING" -> tryStart(enter("DRAWN"), SHEATHE);
            case "ROLLING" -> tryStart(CombatState.INITIAL, ROLL);
            case "DOWNED" -> CombatRules.knockDown(enter("DRAWN"));
            case "charge" -> tryStart(enter("DRAWN"), PRIMARY);
            case "cleave" -> tryStart(enter("charge"), RELEASE);
            case "sweep" -> tryStart(enter("DRAWN"), SECONDARY);
            case "tackle" -> tryStart(enter("charge"), SECONDARY);
            case "bound" -> tryStart(ticks(enter("tackle"), 10), SECONDARY);
            case "upswing_charge" -> tryStart(enter("DRAWN"), BOTH);
            case "upswing" -> tryStart(enter("upswing_charge"), RELEASE);
            case "GUARDING" -> tryStart(enter("DRAWN"), GUARD);
            case "focus_strike" -> tryStart(enter("DRAWN"), FOCUS);
            case "focus_finish" -> ticks(enter("focus_strike").withLanded(), 23);
            case "kick" -> tryStart(enter("GUARDING"), PRIMARY);
            case "heavy_charge" -> tryStart(ticks(enter("cleave"), 14), PRIMARY);
            case "heavy_cleave" -> tryStart(enter("heavy_charge"), RELEASE);
            case "last_charge" -> tryStart(ticks(enter("heavy_cleave"), 18), PRIMARY);
            case "mountainfall" -> tryStart(enter("last_charge"), RELEASE);
            case "late_tackle" -> tryStart(enter("heavy_charge"), SECONDARY);
            default -> throw new IllegalArgumentException(name);
        };
    }

    /** At tick 0 of the guard, with the whole opening ahead. */
    private static CombatState perfectGuard() {
        return CombatRules.block(enter("GUARDING"), 10).state();
    }
}
