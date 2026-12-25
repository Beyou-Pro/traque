package dev.traque.combat.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.traque.combat.rules.Attacks.Blade;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

/** Expected numbers are written out here, never read from the constants in Attacks. */
class AttacksTest {
    private static final double STEP = 0.01;

    @ParameterizedTest
    @CsvSource({
        "0, 0", "1, 0", "11, 0", "12, 1", "23, 1", "24, 2", "35, 2", "36, 3", "47, 3", "48, 3", "49, 2", "69, 2", "70, 2",
    })
    void chargeLevels(int ticks, int level) {
        assertEquals(level, Attacks.chargeLevel(ticks));
    }

    @Test
    void hitsOnlyInsideTheWindow() {
        assertEquals(26, Attacks.move(cleave(0, 0)).ticks());
        for (int tick = 0; tick < 26; tick++) {
            assertEquals(tick >= 5 && tick <= 8, Attacks.isHitting(cleave(tick, 0)), "tick " + tick);
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"SHEATHED", "DRAWING", "DRAWN", "SHEATHING", "ROLLING", "CHARGING"})
    void otherStancesNeverHurt(Stance stance) {
        for (int tick = 0; tick < 70; tick++) {
            CombatState state = new CombatState(stance, tick, 100, true);
            assertNull(Attacks.move(state));
            assertFalse(Attacks.isHitting(state));
            assertEquals(0, Attacks.damage(state));
        }
    }

    @ParameterizedTest
    @CsvSource({
        "0, 10", "1, 16", "2, 24", "3, 36",
    })
    void damageTable(int charge, float damage) {
        assertEquals(damage, Attacks.damage(cleave(6, charge)));
    }

    @Test
    void bladeIsContinuousAndStaysInReach() {
        CombatState state = cleave(0, 0);
        Blade last = Attacks.blade(state, 0);
        for (double ticks = 0; ticks <= 26; ticks += STEP) {
            Blade blade = Attacks.blade(state, ticks);
            String where = "at " + ticks + ": " + blade;
            assertTrue(Math.hypot(blade.tipX(), blade.tipZ()) <= 2.65, where);
            assertTrue(Math.hypot(blade.hiltX(), blade.hiltZ()) <= 0.8, where);
            assertTrue(blade.hiltY() >= 0.8 && blade.hiltY() <= 2.1, where);
            assertTrue(blade.tipY() >= 0, where);
            assertEquals(2, distance(blade.hiltX(), blade.hiltY(), blade.hiltZ(), blade.tipX(), blade.tipY(), blade.tipZ()), 0.01, where);
            assertTrue(distance(last.tipX(), last.tipY(), last.tipZ(), blade.tipX(), blade.tipY(), blade.tipZ()) < 0.05, where);
            assertTrue(distance(last.hiltX(), last.hiltY(), last.hiltZ(), blade.hiltX(), blade.hiltY(), blade.hiltZ()) < 0.05, where);
            last = blade;
        }
    }

    @Test
    void cleaveGoesFromBehindTheHeadToTheGroundInFront() {
        Blade first = Attacks.blade(cleave(0, 0), 5);
        assertTrue(first.tipZ() < -1 && first.tipY() > 1.8, first.toString());
        Blade last = Attacks.blade(cleave(0, 0), 8);
        assertTrue(last.tipZ() > 2.1 && last.tipY() < 0.2, last.toString());

        double furthest = 0;
        for (double ticks = 5; ticks <= 8; ticks += STEP) {
            Blade blade = Attacks.blade(cleave(0, 0), ticks);
            assertEquals(0, blade.tipX(), 1e-9);
            assertTrue(pitch(blade) <= pitch(first) + 1e-9, "never swings back up");
            first = blade;
            furthest = Math.max(furthest, blade.tipZ());
        }
        assertTrue(furthest > 2.55, "reach " + furthest);
    }

    private static CombatState cleave(int ticks, int charge) {
        return new CombatState(Stance.CLEAVING, ticks, 100, true, charge);
    }

    /** Degrees above the horizon in front, past 90 when the blade points backwards. */
    private static double pitch(Blade blade) {
        return Math.toDegrees(Math.atan2(blade.tipY() - blade.hiltY(), blade.tipZ() - blade.hiltZ()));
    }

    private static double distance(double x, double y, double z, double toX, double toY, double toZ) {
        return Math.sqrt(Math.pow(toX - x, 2) + Math.pow(toY - y, 2) + Math.pow(toZ - z, 2));
    }
}
