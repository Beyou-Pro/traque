package dev.wyverncraft.combat.rules;

import dev.wyverncraft.damage.rules.PhysicalType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static dev.wyverncraft.combat.rules.CombatAction.*;
import static dev.wyverncraft.combat.rules.States.name;
import static dev.wyverncraft.combat.rules.States.ticks;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A weapon that has little in common with the greatsword: no guard, nothing for both buttons, a long charge under the right one. */
class MovesetTest {
    private static final Attack JAB = Attack.blade(new Move(10, 2, 4, 6), BladePath.pushed(0.1, 1.2, 0.5, 4), 9);
    private static final Attack THRUST = Attack.blade(new Move(20, 5, 8, 12), BladePath.pushed(0.1, 1.2, 0.5, 5), 10, 20, 30, 40, 50, 60);
    private static final Moveset SPEAR = Moveset.builder()
            .attack("jab", JAB).attack("second_jab", JAB)
            .start(PRIMARY, "jab").after("jab", PRIMARY, "second_jab")
            .charge("aim", SECONDARY, new Hold(5, 5, 10, 60), "thrust").attack("thrust", THRUST)
            .start(SECONDARY, "aim")
            .build();
    private static final CombatState DRAWN = ticks(CombatRules.tryStart(CombatState.INITIAL, DRAW, Handling.NORMAL, SPEAR), 40);

    @Test
    void itsOwnMovesFollowEachOther() {
        CombatState jab = CombatRules.tryStart(DRAWN, PRIMARY);
        assertEquals("jab", jab.move());
        CombatState early = ticks(jab, 5);
        assertSame(early, CombatRules.tryStart(early, PRIMARY));
        assertEquals("second_jab", CombatRules.tryStart(ticks(jab, 6), PRIMARY).move());
        assertEquals("aim", CombatRules.tryStart(ticks(jab, 6), SECONDARY).move());
        assertEquals("DRAWN", name(ticks(jab, 10)));
    }

    @Test
    void aChargeHasAsManyLevelsAsItLikes() {
        CombatState aim = CombatRules.tryStart(DRAWN, SECONDARY);
        for (int level = 0; level <= 5; level++) {
            CombatState thrust = CombatRules.tryStart(ticks(aim, 5 * level), RELEASE);
            assertEquals("thrust", thrust.move());
            assertEquals(level, thrust.charge());
            assertEquals((10 + 10 * level) / 100f, thrust.attack().blow(PhysicalType.PIERCING, thrust.charge()).motion());
        }
        assertEquals(4, ticks(aim, 36).chargeLevel(), "held for too long");
        assertEquals("thrust", ticks(aim, 60).move());
    }

    @Test
    void itRefusesWhatItDoesNotHave() {
        assertFalse(SPEAR.guards() || SPEAR.usesBoth());
        assertSame(DRAWN, CombatRules.tryStart(DRAWN, GUARD));
        assertSame(DRAWN, CombatRules.tryStart(DRAWN, BOTH));
        assertSame(DRAWN, CombatRules.tryStart(DRAWN, RELEASE));
    }

    /** The one in the bag changes nothing to the one in the hands. */
    @Test
    void aWeaponKeepsTheMovesItWasDrawnWith() {
        CombatState jab = CombatRules.tryStart(DRAWN, PRIMARY, Handling.NORMAL, GreatswordMoves.MOVES);
        assertEquals("jab", jab.move());
        CombatState sheathed = ticks(CombatRules.tryStart(DRAWN, SHEATHE), 16);
        assertEquals(CombatState.INITIAL, sheathed.at(0));
        assertSame(GreatswordMoves.MOVES, CombatRules.tryStart(sheathed, DRAW, Handling.NORMAL, GreatswordMoves.MOVES).moves());
    }

    @Test
    void mistakesAreToldWhenTheMovesAreBuilt() {
        Hold hold = new Hold(5, 1, 0, 10);
        assertThrows(IllegalArgumentException.class, () -> Moveset.builder().attack("jab", JAB).attack("jab", JAB));
        assertThrows(IllegalArgumentException.class, () -> Moveset.builder().attack("jab", JAB).charge("jab", PRIMARY, hold, "jab"));
        assertThrows(IllegalStateException.class, () -> Moveset.builder().charge("aim", PRIMARY, hold, "thrust").build());
        assertThrows(IllegalStateException.class, () -> Moveset.builder().start(PRIMARY, "jab").build());
        assertThrows(IllegalStateException.class, () -> Moveset.builder().attack("jab", JAB).after("jab", PRIMARY, "jib").build());
        assertThrows(IllegalStateException.class, () -> Moveset.builder().attack("jab", JAB).whileGuarding(PRIMARY, "jab").build());
        assertThrows(IllegalArgumentException.class, () -> new Move(10, 4, 4, 6));
        assertThrows(IllegalArgumentException.class, () -> new Hold(5, 3, 0, 15));
    }

    @ParameterizedTest
    @EnumSource(mode = EnumSource.Mode.EXCLUDE, names = {"PRIMARY", "SECONDARY", "BOTH", "SPECIAL", "FOCUS"})
    void onlyButtonsStartMoves(CombatAction action) {
        assertThrows(IllegalArgumentException.class, () -> Moveset.builder().attack("jab", JAB).start(action, "jab"));
    }
}
