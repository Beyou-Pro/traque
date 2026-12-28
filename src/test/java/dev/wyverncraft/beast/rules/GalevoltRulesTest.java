package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.GalevoltCharge.Level;
import dev.wyverncraft.beast.rules.GalevoltCharge.Thresholds;
import dev.wyverncraft.beast.rules.GalevoltMind.Scene;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumSet;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static dev.wyverncraft.beast.rules.GalevoltMove.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GalevoltRulesTest {
    // Moves

    /** Its rage only shortens the preparation: every tick that hurts is played once, whole. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void rageNeverChangesTheStrike(GalevoltMove move) {
        for (boolean rage : new boolean[] {false, true}) {
            assertEquals(0, move.moment(0, rage));
            assertEquals(move.move().ticks(), move.moment(move.length(rage), rage), 1e-3);
            Set<Integer> seen = new TreeSet<>();
            for (int tick = 0; tick < move.length(rage); tick++) {
                float moment = move.moment(tick, rage);
                if (move.isAttack() && moment >= move.move().hitsFrom() && moment <= move.move().hitsTo()) {
                    assertEquals(Math.round(moment), moment, 1e-4);
                    assertTrue(seen.add(Math.round(moment)));
                }
            }
            if (move.isAttack()) {
                assertEquals(move.move().hitsTo() - move.move().hitsFrom() + 1, seen.size());
            }
        }
    }

    /** Two thirds of a second to see anything coming, more for what is heavy. */
    @ParameterizedTest
    @EnumSource(GalevoltMove.class)
    void everyAttackIsAnnounced(GalevoltMove move) {
        if (move.isAttack()) {
            int prepares = 0;
            while (move.moment(prepares, true) < move.move().hitsFrom()) prepares++;
            assertTrue(prepares >= (move.move().heavy() ? 20 : 15), move + " after " + prepares);
        }
    }

    // Charge

    @Test
    void itChargesThroughItsLevelsAndGivesEverything() {
        var charge = new GalevoltCharge();
        assertEquals(Level.NORMAL, charge.level(Thresholds.ORDINARY));
        charge.gain(25);
        assertEquals(Level.CHARGING, charge.level(Thresholds.ORDINARY));
        charge.gain(35);
        assertEquals(Level.CHARGED, charge.level(Thresholds.ORDINARY));
        charge.gain(1000);
        assertEquals(GalevoltCharge.MOST, charge.held());
        assertEquals(Level.OVERCHARGED, charge.level(Thresholds.ORDINARY));
        charge.discharge();
        assertEquals(Level.DISCHARGED, charge.level(Thresholds.ORDINARY));
        charge.gain(50);
        assertEquals(0, charge.held(), "nothing charges it now");
        for (int i = 0; i < GalevoltCharge.DISCHARGED_TICKS; i++) charge.tick();
        charge.gain(10);
        assertEquals(10, charge.held(), 1e-9);
    }

    /** Breaking it makes its great discharge weaker, never earlier. */
    @Test
    void brokenPartsHoldLess() {
        var whole = new GalevoltCharge();
        var broken = new GalevoltCharge();
        whole.hold(100);
        whole.broken(4);
        assertEquals(60, whole.capacity());
        assertEquals(60, whole.held());
        whole.lose(100);
        assertEquals(0, whole.held());

        broken.broken(4);
        int ticks = 0;
        while (broken.level(Thresholds.ORDINARY) != Level.OVERCHARGED) {
            broken.gain(1);
            ticks++;
        }
        assertEquals(100, ticks, 1);
        assertEquals(0.6, GalevoltMind.strength(ULTIMATE, Level.OVERCHARGED, false, broken.capacity()), 1e-9);
    }

    /** About two minutes of fight, or a little more than one on sand. */
    @Test
    void itTakesTimeToCharge() {
        double attacks = 0.4;
        double seconds = GalevoltCharge.MOST / (GalevoltCharge.FIGHT * 20 + attacks);
        assertTrue(seconds > 90 && seconds < 150, seconds + " s");
        double onSand = GalevoltCharge.MOST / ((GalevoltCharge.FIGHT + GalevoltCharge.SAND / 2) * 20 + attacks);
        assertTrue(onSand < seconds * 0.8, onSand + " s");
    }

    // Rage

    @Test
    void itRagesTwice() {
        var temper = new GalevoltTemper();
        assertFalse(temper.tick(0.61f));
        assertTrue(temper.tick(0.6f));
        assertTrue(temper.isEnraged());
        for (int i = 0; i < GalevoltTemper.RAGE_TICKS; i++) assertFalse(temper.tick(0.5f));
        assertFalse(temper.isEnraged());
        assertTrue(temper.tick(0.25f));
        assertFalse(temper.tick(0.1f));

        var loaded = new GalevoltTemper();
        loaded.load(temper.save());
        assertTrue(loaded.isEnraged());
        assertFalse(loaded.tick(0.1f), "not a third time");
        loaded.load(new int[0]);
        assertTrue(loaded.isEnraged(), "what was saved by nobody changes nothing");

        // Both at once count for one.
        assertTrue(new GalevoltTemper().tick(0.2f));
        temper.calm();
        assertFalse(temper.isEnraged());
    }

    // Mind

    private static Scene scene(double distance, double angle, Level level) {
        return new Scene(distance, angle, level, false, false, true, false);
    }

    /** All that it can choose there. */
    private static Set<GalevoltMove> choices(Scene scene) {
        var seen = EnumSet.noneOf(GalevoltMove.class);
        for (int i = 0; i < 1000; i++) {
            var move = new GalevoltMind().choose(scene, i / 1000.0);
            if (move != null) seen.add(move);
        }
        return seen;
    }

    @Test
    void itChoosesByDistanceAngleAndCharge() {
        assertEquals(EnumSet.of(LEFT_SWEEP, RIGHT_SWEEP, LEFT_SLAM, PIN, TAIL_SWEEP, DISCHARGE), choices(scene(3, -20, Level.CHARGED)));
        assertEquals(EnumSet.of(LEFT_SWEEP, RIGHT_SWEEP, LEFT_SLAM, RIGHT_SLAM, PIN, TAIL_SWEEP, DISCHARGE, LEAP, BEAM), choices(scene(5, 0, Level.CHARGED)));
        assertEquals(EnumSet.of(TAIL_SWEEP, DISCHARGE), choices(scene(5, 170, Level.NORMAL)));
        assertEquals(EnumSet.of(LEAP, HORN_CHARGE), choices(scene(12, 0, Level.NORMAL)));
        assertEquals(EnumSet.of(LEAP, HORN_CHARGE, BEAM), choices(scene(12, 0, Level.CHARGING)));
        assertEquals(EnumSet.of(BEAM), choices(scene(25, 0, Level.CHARGED)));
        assertEquals(Set.of(), choices(scene(25, 0, Level.DISCHARGED)));
        assertEquals(Set.of(), choices(scene(12, 120, Level.CHARGED)), "it turns first");
        assertEquals(Set.of(), choices(scene(40, 0, Level.OVERCHARGED)));
        assertEquals(EnumSet.of(TAKEOFF), choices(scene(12, 0, Level.OVERCHARGED)), "even without the time to fly");
        assertEquals(EnumSet.of(LEAP, HORN_CHARGE, BEAM), choices(new Scene(12, 0, Level.OVERCHARGED, false, false, false, false)), "not under a roof");
        assertTrue(choices(new Scene(12, 0, Level.NORMAL, false, false, true, true)).contains(TAKEOFF));
    }

    @Test
    void neverTwiceTheSameWhenItCanDoSomethingElse() {
        var mind = new GalevoltMind();
        var random = new Random(4);
        GalevoltMove before = null;
        for (int i = 0; i < 2000; i++) {
            var next = mind.choose(scene(5, random.nextInt(360) - 180, Level.NORMAL), random.nextDouble());
            assertNotEquals(before, next);
            mind.began(before = next);
        }
        mind = new GalevoltMind();
        mind.began(BEAM);
        assertEquals(BEAM, mind.choose(scene(25, 0, Level.CHARGED), 0), "it knows nothing else from there");
    }

    @Test
    void whatItDoesInTheSky() {
        var mind = new GalevoltMind();
        for (int i = 0; i < 100; i++) assertNotEquals(AIR_BEAM, mind.chooseInTheAir(12, Level.NORMAL, true, i / 100.0));
        assertEquals(AIR_BEAM, mind.chooseInTheAir(25, Level.CHARGED, true, 0.5));
        assertNull(mind.chooseInTheAir(25, Level.NORMAL, true, 0.5));
        for (int i = 0; i < 100; i++) assertNotEquals(DIVE, mind.chooseInTheAir(12, Level.CHARGED, false, i / 100.0), "it stays there first");
        for (int i = 0; i < 100; i++) assertEquals(ULTIMATE, mind.chooseInTheAir(12, Level.OVERCHARGED, true, i / 100.0));
        assertNull(mind.chooseInTheAir(40, Level.OVERCHARGED, true, 0.5));
        assertEquals(DIVE, mind.comesDown(12, 0.2));
        assertEquals(LANDING, mind.comesDown(12, 0.7));
        assertEquals(LANDING, mind.comesDown(25, 0.2));
    }

    @Test
    void itOnlyChainsInItsRageAndNotForever() {
        var mind = new GalevoltMind();
        int calm = mind.pause(false, Level.NORMAL, false, 0.5, 0);
        assertTrue(calm > 20, "pause " + calm);
        assertTrue(mind.pause(false, Level.CHARGED, false, 0.5, 0) < calm);
        assertTrue(mind.pause(false, Level.NORMAL, true, 0.5, 0) < 10);
        assertTrue(mind.pause(false, Level.NORMAL, true, 0.5, 0) < 10);
        int after = mind.pause(false, Level.NORMAL, true, 0.5, 0);
        assertTrue(after > 10 && after < calm, "a break after three attacks, " + after);
    }

    @Test
    void itHurtsMoreInItsRageAndCharged() {
        assertEquals(1, GalevoltMind.strength(PIN, Level.CHARGING, false, 100));
        assertEquals(1.15, GalevoltMind.strength(PIN, Level.NORMAL, true, 100), 1e-9);
        assertEquals(1.15 * 1.15, GalevoltMind.strength(PIN, Level.CHARGED, true, 80), 1e-9);
    }
}
