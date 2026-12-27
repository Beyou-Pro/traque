package dev.wyverncraft.combat.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.wyverncraft.combat.rules.Attacks.Blade;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Damage;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Optional;

/** Expected numbers are written out here, never read from the constants in Attacks. */
class AttacksTest {
    private static final double STEP = 0.01;

    @ParameterizedTest
    @CsvSource({
        "0, 0", "1, 0", "11, 0", "12, 1", "23, 1", "24, 2", "35, 2", "36, 3", "47, 3", "48, 3", "49, 2", "69, 2", "70, 2",
    })
    void chargeLevels(int ticks, int level) {
        assertEquals(level, Attacks.chargeLevel(ticks, Handling.NORMAL));
    }

    @ParameterizedTest
    @CsvSource({
        "CLEAVING, 0, 26, 5, 8", "CLEAVING, 1, 30, 7, 10", "CLEAVING, 2, 48, 17, 20", "SWEEPING, 0, 18, 4, 8",
        "TACKLING, 1, 18, 3, 7", "LEAPING, 0, 26, 7, 11", "RISING, 0, 24, 6, 10", "KICKING, 0, 14, 4, 6",
    })
    void hitsOnlyInsideTheWindow(Stance attack, int combo, int duration, int from, int to) {
        assertEquals(duration, Attacks.move(state(attack, 0, 0, combo)).ticks());
        for (int tick = 0; tick < duration; tick++) {
            assertEquals(tick >= from && tick <= to, Attacks.isHitting(state(attack, tick, 0, combo)),
                    attack + " tick " + tick);
        }
    }

    @ParameterizedTest
    @EnumSource(names = {"SHEATHED", "DRAWING", "DRAWN", "SHEATHING", "ROLLING", "CHARGING", "GUARDING"})
    void otherStancesNeverHurt(Stance stance) {
        for (int tick = 0; tick < 70; tick++) {
            CombatState state = state(stance, tick, 0, 0);
            assertNull(Attacks.move(state));
            assertFalse(Attacks.isHitting(state));
            assertNull(Attacks.blow(state, PhysicalType.SEVERING));
            assertEquals(0, Attacks.advance(state));
        }
    }

    /** With an ordinary weapon and a yellow edge on an ordinary body. */
    @ParameterizedTest
    @CsvSource({
        "CLEAVING, 0, 0, 10", "CLEAVING, 0, 1, 16", "CLEAVING, 0, 2, 24", "CLEAVING, 0, 3, 36",
        "CLEAVING, 1, 0, 12", "CLEAVING, 1, 1, 20", "CLEAVING, 1, 2, 30", "CLEAVING, 1, 3, 44",
        "CLEAVING, 2, 0, 18", "CLEAVING, 2, 1, 32", "CLEAVING, 2, 2, 50", "CLEAVING, 2, 3, 75",
        "SWEEPING, 0, 0, 7", "TACKLING, 1, 0, 5", "LEAPING, 0, 0, 15", "RISING, 0, 0, 12", "KICKING, 0, 0, 2",
    })
    void damageTable(Stance attack, int combo, int charge, float damage) {
        var weapon = new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), 0);
        var blow = Attacks.blow(state(attack, 6, charge, combo), weapon.type());
        assertEquals(damage, Damage.of(weapon, Sharpness.YELLOW, blow, HitZones.DEFAULT, Critical.NONE).total());
    }

    @ParameterizedTest
    @CsvSource({
        "CLEAVING, 0, 0", "CLEAVING, 1, 0.6", "CLEAVING, 2, 1.2", "SWEEPING, 0, 0", "TACKLING, 1, 1.5",
        "LEAPING, 0, 2.52", "RISING, 0, 0", "KICKING, 0, 0",
    })
    void blocksCarriedForward(Stance attack, int combo, double blocks) {
        double total = 0;
        for (int tick = 0; tick < 48; tick++) {
            total += Attacks.advance(state(attack, tick, 0, combo));
        }
        assertEquals(blocks, total, 1e-9);
    }

    @ParameterizedTest
    @CsvSource({
        "CLEAVING, 0, 26", "CLEAVING, 1, 30", "CLEAVING, 2, 48", "SWEEPING, 0, 18", "LEAPING, 0, 26", "RISING, 0, 24",
    })
    void bladeIsContinuousAndStaysInReach(Stance attack, int combo, int duration) {
        CombatState state = state(attack, 0, 0, combo);
        Blade last = Attacks.blade(state, 0);
        for (double ticks = 0; ticks <= duration; ticks += STEP) {
            Blade blade = Attacks.blade(state, ticks);
            String where = attack + " at " + ticks + ": " + blade;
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

    @ParameterizedTest
    @CsvSource({"TACKLING, 3, 7, 1, 0, 1.2", "KICKING, 4, 6, 0.6, 0.4, 1.5"})
    void shoulderAndFootArePushedForward(Stance attack, int from, int to, double width, double near, double far) {
        CombatState state = state(attack, 0, 0, 0);
        assertEquals(near, Attacks.blade(state, from).tipZ(), 1e-9);
        assertEquals(far, Attacks.blade(state, to).tipZ(), 1e-9);
        double last = near;
        for (double ticks = from; ticks <= to; ticks += STEP) {
            Blade bar = Attacks.blade(state, ticks);
            assertEquals(width, bar.tipX() - bar.hiltX(), 1e-9);
            assertEquals(bar.hiltZ(), bar.tipZ());
            assertTrue(bar.tipZ() >= last, "never comes back");
            last = bar.tipZ();
        }
    }

    @Test
    void upswingGoesFromTheGroundToBehindTheHead() {
        CombatState rising = state(Stance.RISING, 0, 0, 0);
        Blade first = Attacks.blade(rising, 6), last = Attacks.blade(rising, 10);
        assertTrue(first.tipZ() > 2.1 && first.tipY() < 0.2, first.toString());
        assertTrue(last.tipZ() < -1 && last.tipY() > 1.8, last.toString());
    }

    @Test
    void cleaveGoesFromBehindTheHeadToTheGroundInFront() {
        Blade first = Attacks.blade(state(Stance.CLEAVING, 0, 0, 0), 5);
        assertTrue(first.tipZ() < -1 && first.tipY() > 1.8, first.toString());
        Blade last = Attacks.blade(state(Stance.CLEAVING, 0, 0, 0), 8);
        assertTrue(last.tipZ() > 2.1 && last.tipY() < 0.2, last.toString());

        double furthest = 0;
        for (double ticks = 5; ticks <= 8; ticks += STEP) {
            Blade blade = Attacks.blade(state(Stance.CLEAVING, 0, 0, 0), ticks);
            assertEquals(0, blade.tipX(), 1e-9);
            assertTrue(pitch(blade) <= pitch(first) + 1e-9, "never swings back up");
            first = blade;
            furthest = Math.max(furthest, blade.tipZ());
        }
        assertTrue(furthest > 2.55, "reach " + furthest);
    }

    @ParameterizedTest
    @CsvSource({"SWEEPING, 4, 8, 80", "LEAPING, 7, 11, 100"})
    void sweepsGoFromRightToLeft(Stance attack, int from, int to, double halfAngle) {
        CombatState state = state(attack, 0, 0, 0);
        Blade first = Attacks.blade(state, from), last = Attacks.blade(state, to);
        assertEquals(-halfAngle, bearing(first), 0.001);
        assertEquals(halfAngle, bearing(last), 0.001);

        for (double ticks = from; ticks <= to; ticks += STEP) {
            Blade blade = Attacks.blade(state, ticks);
            assertTrue(bearing(blade) >= bearing(first), "never swings back");
            assertTrue(blade.tipY() >= 0.8 && blade.tipY() <= 1.2, "waist height");
            assertEquals(blade.hiltY(), blade.tipY(), "level");
            assertTrue(Math.hypot(blade.tipX(), blade.tipZ()) > 2.55, "full reach");
            first = blade;
        }
    }

    private static CombatState state(Stance stance, int ticks, int charge, int combo) {
        return new CombatState(stance, ticks, new Stamina(100), true, charge, combo, 0);
    }

    /** Degrees above the horizon in front, past 90 when the blade points backwards. */
    private static double pitch(Blade blade) {
        return Math.toDegrees(Math.atan2(blade.tipY() - blade.hiltY(), blade.tipZ() - blade.hiltZ()));
    }

    /** Degrees to the left of straight ahead. */
    private static double bearing(Blade blade) {
        return Math.toDegrees(Math.atan2(blade.tipX(), blade.tipZ()));
    }

    private static double distance(double x, double y, double z, double toX, double toY, double toZ) {
        return Math.sqrt(Math.pow(toX - x, 2) + Math.pow(toY - y, 2) + Math.pow(toZ - z, 2));
    }

    /** The shoulder and the foot crush, whatever the blade is made for. */
    @Test
    void onlyTheBladeCarriesTheElement() {
        for (PhysicalType blade : PhysicalType.values()) {
            for (Stance stance : new Stance[] {Stance.CLEAVING, Stance.SWEEPING, Stance.LEAPING, Stance.RISING}) {
                var blow = Attacks.blow(state(stance, 6, 1, 0), blade);
                assertEquals(blade, blow.type());
                assertEquals(0.4f + blow.motion(), blow.element(), 1e-6f);
            }
            for (Stance stance : new Stance[] {Stance.TACKLING, Stance.KICKING}) {
                var blow = Attacks.blow(state(stance, 6, 0, 0), blade);
                assertEquals(PhysicalType.CRUSHING, blow.type());
                assertEquals(0, blow.element());
            }
        }
    }
}
