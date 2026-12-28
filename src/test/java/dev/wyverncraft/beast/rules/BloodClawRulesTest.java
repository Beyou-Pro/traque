package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BloodClawMind.Scene;
import dev.wyverncraft.beast.rules.BloodClawMove.Tempo;
import dev.wyverncraft.beast.rules.BloodClawTemper.Mood;
import dev.wyverncraft.beast.rules.BloodClawTemper.Turn;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static dev.wyverncraft.beast.rules.BloodClawMove.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BloodClawRulesTest {
    private static final Tempo FURY = new Tempo(true, false), TIRED = new Tempo(false, true);

    @ParameterizedTest
    @EnumSource(BloodClawMove.class)
    void everyBlowFallsWhileItStrikes(BloodClawMove move) {
        for (var blow : move.blows()) {
            assertTrue(blow.from() >= move.strikesFrom() && blow.to() <= move.recoversFrom(), blow.toString());
        }
    }

    /** Its fury only shortens the warning, its exhaustion only lengthens the opening: what hurts keeps its rhythm. */
    @ParameterizedTest
    @EnumSource(BloodClawMove.class)
    void theRhythmNeverChangesTheStrike(BloodClawMove move) {
        for (var tempo : List.of(Tempo.ORDINARY, FURY, TIRED)) {
            assertEquals(0, move.moment(0, tempo));
            assertEquals(move.ticks(), move.moment(move.length(tempo), tempo), 1e-3);
            int seen = 0;
            for (int tick = 0; tick < move.length(tempo); tick++) {
                float moment = move.moment(tick, tempo);
                if (moment >= move.strikesFrom() && moment < move.recoversFrom()) {
                    assertEquals(Math.round(moment), moment, 1e-4);
                    seen++;
                }
            }
            assertEquals(move.recoversFrom() - move.strikesFrom(), seen);
        }
    }

    @Test
    void furyPreparesFasterButNeverWithoutWarning() {
        for (var move : values()) {
            assertTrue(move.length(FURY) <= move.ticks());
            if (move.isAttack()) {
                int prepares = 0;
                while (move.moment(prepares, FURY) < move.strikesFrom()) {
                    prepares++;
                }
                assertTrue(prepares >= 6, move + " " + prepares);
            }
        }
        assertEquals(SLAM.ticks() + 30, SLAM.length(TIRED));
    }

    @Test
    void theTailGoesAllAround() {
        assertEquals(0, SWEEP.turn(9));
        assertEquals(-180, SWEEP.turn(15), 1);
        assertEquals(0, SWEEP.turn(20));
        assertEquals(0, BITE.turn(15));
    }

    private static Map<BloodClawMove, Double> chances(Scene scene) {
        Map<BloodClawMove, Double> chances = new EnumMap<>(BloodClawMove.class);
        for (int i = 0; i < 1000; i++) {
            var move = new BloodClawMind().choose(scene, i / 1000.0);
            if (move != null) {
                chances.merge(move, 0.1, Double::sum);
            }
        }
        return chances;
    }

    @Test
    void itsChoicesDependOnTheDistance() {
        var contact = chances(new Scene(3, false, false, false, false, false));
        assertEquals(45, contact.get(SLASH), 0.5);
        assertEquals(20, contact.get(FEINT), 0.5);
        assertEquals(20, contact.get(SWEEP), 0.5);
        assertEquals(15, contact.get(SLAM), 0.5);
        var middle = chances(new Scene(6, true, false, false, false, false));
        assertEquals(50, middle.get(BITE), 0.5);
        assertEquals(30, middle.get(POUNCE), 0.5);
        assertEquals(20, middle.get(RICOCHET), 0.5);
        var far = chances(new Scene(12, true, false, false, false, false));
        assertEquals(40, far.get(RICOCHET), 0.5);
        assertEquals(40, far.get(POUNCE), 0.5);
        assertEquals(80, far.values().stream().mapToDouble(chance -> chance).sum(), 0.5, "the rest of the time it zigzags");
        assertTrue(chances(new Scene(20, true, false, true, false, false)).isEmpty());
        assertFalse(chances(new Scene(12, false, false, false, false, false)).containsKey(RICOCHET), "no wall");
    }

    @Test
    void theFlurryIsForItsFury() {
        for (double distance : new double[] {3, 6, 12}) {
            assertFalse(chances(new Scene(distance, true, true, false, false, false)).containsKey(FLURRY));
            assertFalse(chances(new Scene(distance, true, true, false, true, false)).containsKey(FLURRY));
        }
        double usual = chances(new Scene(3, false, false, true, false, false)).get(FLURRY), fed = chances(new Scene(3, false, false, true, false, true)).get(FLURRY);
        assertTrue(fed > usual * 1.5);
    }

    @Test
    void huntersOnItsSidesMeetItsTail() {
        assertTrue(chances(new Scene(3, false, true, false, false, false)).get(SWEEP) > 30);
    }

    @Test
    void neverThreeTimesTheSameInARow() {
        var mind = new BloodClawMind();
        var random = new Random(4);
        BloodClawMove last = null, before = null;
        for (int i = 0; i < 2000; i++) {
            var move = mind.choose(new Scene(i % 17, i % 2 == 0, false, i % 3 == 0, false, false), random.nextDouble());
            if (move != null) {
                assertFalse(move == last && move == before);
                mind.began(move);
                before = last;
                last = move;
            }
        }
    }

    @Test
    void itsAttacksFollowEachOther() {
        assertEquals(List.of(BITE), BloodClawMind.chain(SLASH, false, false, 0));
        assertEquals(List.of(), BloodClawMind.chain(SLASH, false, false, 0.99));
        assertEquals(List.of(SLASH, FEINT, SLAM), BloodClawMind.chain(POUNCE, true, false, 0.99));
        assertEquals(List.of(), BloodClawMind.chain(POUNCE, false, true, 0));
    }

    @Test
    void itRagesAtEachQuarterThenTires() {
        var temper = new BloodClawTemper();
        assertEquals(Turn.NOTHING, temper.tick(0.8f));
        assertEquals(Turn.RAGES, temper.tick(0.74f));
        for (int i = 1; i < BloodClawTemper.FURY_TICKS; i++) {
            assertEquals(Turn.NOTHING, temper.tick(0.7f));
        }
        assertEquals(Turn.TIRES, temper.tick(0.7f));
        assertEquals(Mood.TIRED, temper.mood());
        for (int i = 1; i < BloodClawTemper.TIRED_TICKS; i++) {
            assertEquals(Turn.NOTHING, temper.tick(0.7f));
        }
        assertEquals(Turn.RECOVERS, temper.tick(0.7f));
        assertEquals(Turn.NOTHING, temper.tick(0.7f), "once for each quarter");
        assertEquals(Turn.RAGES, temper.tick(0.5f));
    }

    @Test
    void itFeastsOnceInItsLife() {
        var temper = new BloodClawTemper();
        temper.tick(0.3f);
        int starved = 0;
        for (int i = 0; i < 5000; i++) {
            starved += temper.tick(0.3f) == Turn.STARVES ? 1 : 0;
        }
        assertEquals(1, starved);
        temper.feast();
        assertTrue(temper.isFed());
        var loaded = new BloodClawTemper();
        loaded.load(temper.save());
        assertTrue(loaded.isFed());
        temper.calm();
        assertEquals(Mood.ORDINARY, temper.mood());
        assertNotEquals(Mood.ORDINARY, loaded.mood());
    }
}
