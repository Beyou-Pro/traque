package dev.wyverncraft.combat.rules;

import static dev.wyverncraft.combat.rules.States.state;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.wyverncraft.combat.rules.BladePath.Blade;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Damage;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.List;
import java.util.Optional;

/** Expected numbers are written out here, never read from {@link GreatswordMoves}. */
class AttacksTest {
    private static final double STEP = 0.01;

    @ParameterizedTest
    @CsvSource({
        "0, 0", "1, 0", "11, 0", "12, 1", "23, 1", "24, 2", "35, 2", "36, 3", "47, 3", "48, 3", "49, 2", "69, 2", "70, 2",
    })
    void chargeLevels(int ticks, int level) {
        for (String charge : States.CHARGES) {
            assertEquals(level, state(charge, ticks).chargeLevel());
        }
    }

    @ParameterizedTest
    @CsvSource({
        "cleave, 26, 5, 8", "heavy_cleave, 30, 7, 10", "mountainfall, 48, 17, 20", "sweep, 18, 4, 8",
        "tackle, 18, 3, 7", "bound, 26, 7, 11", "upswing, 24, 6, 10", "kick, 14, 4, 6",
    })
    void hitsOnlyInsideTheWindow(String attack, int duration, int from, int to) {
        assertEquals(duration, attack(attack).move().ticks());
        for (int tick = 0; tick < duration; tick++) {
            assertEquals(tick >= from && tick <= to, state(attack, tick).isHitting(),
                    attack + " tick " + tick);
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"SHEATHED", "DRAWING", "DRAWN", "SHEATHING", "ROLLING", "charge", "GUARDING"})
    void otherStancesNeverHurt(String stance) {
        for (int tick = 0; tick < 70; tick++) {
            CombatState state = state(stance, tick);
            assertNull(state.attack());
            assertFalse(state.isHitting());
        }
    }

    /** With an ordinary weapon and a yellow edge on an ordinary body. */
    @ParameterizedTest
    @CsvSource({
        "cleave, 0, 10", "cleave, 1, 16", "cleave, 2, 24", "cleave, 3, 36",
        "heavy_cleave, 0, 12", "heavy_cleave, 1, 20", "heavy_cleave, 2, 30", "heavy_cleave, 3, 44",
        "mountainfall, 0, 18", "mountainfall, 1, 32", "mountainfall, 2, 50", "mountainfall, 3, 75",
        "sweep, 0, 7", "tackle, 0, 5", "bound, 0, 15", "upswing, 0, 12", "kick, 0, 2",
    })
    void damageTable(String attack, int charge, float damage) {
        var weapon = new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), 0);
        var blow = attack(attack).blow(weapon.type(), charge);
        assertEquals(damage, Damage.of(weapon, Sharpness.YELLOW, blow, HitZones.DEFAULT, Critical.NONE).total());
    }

    @ParameterizedTest
    @CsvSource({
        "cleave, 0", "heavy_cleave, 0.6", "mountainfall, 1.2", "sweep, 0", "tackle, 1.5",
        "bound, 2.52", "upswing, 0", "kick, 0",
    })
    void blocksCarriedForward(String attack, double blocks) {
        double total = 0;
        for (int tick = 0; tick < 48; tick++) {
            total += attack(attack).advance(tick);
        }
        assertEquals(blocks, total, 1e-9);
    }

    @ParameterizedTest
    @CsvSource({
        "cleave, 26", "heavy_cleave, 30", "mountainfall, 48", "sweep, 18", "bound, 26", "upswing, 24",
    })
    void bladeIsContinuousAndStaysInReach(String name, int duration) {
        Attack attack = attack(name);
        Blade last = attack.blade(0);
        for (double ticks = 0; ticks <= duration; ticks += STEP) {
            Blade blade = attack.blade(ticks);
            String where = name + " at " + ticks + ": " + blade;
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
    @CsvSource({"tackle, 3, 7, 1, 0, 1.2", "kick, 4, 6, 0.6, 0.4, 1.5"})
    void shoulderAndFootArePushedForward(String name, int from, int to, double width, double near, double far) {
        Attack attack = attack(name);
        assertEquals(near, attack.blade(from).tipZ(), 1e-9);
        assertEquals(far, attack.blade(to).tipZ(), 1e-9);
        double last = near;
        for (double ticks = from; ticks <= to; ticks += STEP) {
            Blade bar = attack.blade(ticks);
            assertEquals(width, bar.tipX() - bar.hiltX(), 1e-9);
            assertEquals(bar.hiltZ(), bar.tipZ());
            assertTrue(bar.tipZ() >= last, "never comes back");
            last = bar.tipZ();
        }
    }

    @Test
    void upswingGoesFromTheGroundToBehindTheHead() {
        Attack rising = attack("upswing");
        Blade first = rising.blade(6), last = rising.blade(10);
        assertTrue(first.tipZ() > 2.1 && first.tipY() < 0.2, first.toString());
        assertTrue(last.tipZ() < -1 && last.tipY() > 1.8, last.toString());
    }

    @Test
    void cleaveGoesFromBehindTheHeadToTheGroundInFront() {
        Blade first = attack("cleave").blade(5);
        assertTrue(first.tipZ() < -1 && first.tipY() > 1.8, first.toString());
        Blade last = attack("cleave").blade(8);
        assertTrue(last.tipZ() > 2.1 && last.tipY() < 0.2, last.toString());

        double furthest = 0;
        for (double ticks = 5; ticks <= 8; ticks += STEP) {
            Blade blade = attack("cleave").blade(ticks);
            assertEquals(0, blade.tipX(), 1e-9);
            assertTrue(pitch(blade) <= pitch(first) + 1e-9, "never swings back up");
            first = blade;
            furthest = Math.max(furthest, blade.tipZ());
        }
        assertTrue(furthest > 2.55, "reach " + furthest);
    }

    @ParameterizedTest
    @CsvSource({"sweep, 4, 8, 80", "bound, 7, 11, 100"})
    void sweepsGoFromRightToLeft(String name, int from, int to, double halfAngle) {
        Attack attack = attack(name);
        Blade first = attack.blade(from), last = attack.blade(to);
        assertEquals(-halfAngle, bearing(first), 0.001);
        assertEquals(halfAngle, bearing(last), 0.001);

        for (double ticks = from; ticks <= to; ticks += STEP) {
            Blade blade = attack.blade(ticks);
            assertTrue(bearing(blade) >= bearing(first), "never swings back");
            assertTrue(blade.tipY() >= 0.8 && blade.tipY() <= 1.2, "waist height");
            assertEquals(blade.hiltY(), blade.tipY(), "level");
            assertTrue(Math.hypot(blade.tipX(), blade.tipZ()) > 2.55, "full reach");
            first = blade;
        }
    }

    private static Attack attack(String name) {
        return GreatswordMoves.MOVES.attack(name);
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
            for (String attack : List.of("cleave", "sweep", "bound", "upswing")) {
                var blow = attack(attack).blow(blade, 1);
                assertEquals(blade, blow.type());
                assertEquals(0.4f + blow.motion(), blow.element(), 1e-6f);
            }
            for (String attack : List.of("tackle", "late_tackle", "kick")) {
                var blow = attack(attack).blow(blade, 0);
                assertEquals(PhysicalType.CRUSHING, blow.type());
                assertEquals(0, blow.element());
            }
        }
    }
}
