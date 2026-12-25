package dev.traque.beast.rules;

import dev.traque.beast.rules.BeastMove.Zone;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BeastMoveTest {
    private static final double RADIUS = 0.3, HEIGHT = 1.8;
    private static final BeastMove FRONT = new BeastMove(30, 5, 10, 12, 1, false, new Zone(3, 2, 20, 0, 0));
    private static final BeastMove SPIN = SparringMove.SPIN.move();

    /** A player standing on the same floor, in this direction: 0 in front, positive to the left. */
    private static boolean hurts(BeastMove move, int tick, double degrees, double distance, double radius) {
        double angle = Math.toRadians(degrees);
        return move.hurts(tick, Math.sin(angle) * distance, Math.cos(angle) * distance, radius, 0, HEIGHT);
    }

    @Test
    void hurtsOnlyDuringItsWindow() {
        for (int tick = -1; tick <= 31; tick++) {
            assertEquals(tick >= 10 && tick <= 12, hurts(FRONT, tick, 0, 2, RADIUS), "tick " + tick);
        }
    }

    // At 2 blocks, a radius of 0.3 adds 8.6 degrees to the 20 of the zone.
    @ParameterizedTest
    @CsvSource({"0, true", "28, true", "-28, true", "29, false", "-29, false", "90, false", "-90, false", "180, false", "-179, false"})
    void coversTheSameAngleOnBothSides(double degrees, boolean hurt) {
        assertEquals(hurt, hurts(FRONT, 11, degrees, 2, RADIUS));
    }

    @Test
    void reachCountsTheWidthOfTheBody() {
        assertTrue(hurts(FRONT, 11, 0, 3.29, RADIUS));
        assertFalse(hurts(FRONT, 11, 0, 3.31, RADIUS));
        assertFalse(hurts(FRONT, 11, 0, 3.29, 0.2));
        assertTrue(hurts(FRONT, 11, 180, 0.25, RADIUS), "a body on the axis is hurt from any side");
        assertTrue(hurts(FRONT, 11, 0, 0, 0));
    }

    @ParameterizedTest
    @CsvSource({"0, 1.8, true", "1.9, 3.7, true", "2.1, 3.9, false", "-1.7, 0.1, true", "-1.9, -0.1, false"})
    void heightIsMeasuredFromTheFeet(double bottom, double top, boolean hurt) {
        assertEquals(hurt, FRONT.hurts(11, 0, 2, RADIUS, bottom, top));
    }

    /** From one tick to the next the middle goes on where it stopped, and it goes around once. */
    @Test
    void spinGoesAroundExactlyOnce() {
        assertEquals(-180, SPIN.angle(SPIN.hitsFrom()));
        assertEquals(180, SPIN.angle(SPIN.hitsTo() + 1));
        for (int tick = SPIN.hitsFrom(); tick <= SPIN.hitsTo(); tick++) {
            assertEquals(60, SPIN.angle(tick + 1) - SPIN.angle(tick), 1e-9);
        }
    }

    /** With 15 degrees on either side, a direction is swept during one tick, or two around the change of tick. */
    @Test
    void spinReachesEveryDirectionOnce() {
        for (double degrees = -179.5; degrees < 180; degrees++) {
            double direction = degrees;
            List<Integer> ticks = IntStream.rangeClosed(0, SPIN.ticks()).filter(tick -> hurts(SPIN, tick, direction, 2, 0)).boxed().toList();
            // The path begins and ends behind: only there is it met at both ends.
            int most = Math.abs(degrees) > 165 ? 2 : 1 + (Math.abs(Math.IEEEremainder(degrees, 60)) < 15 ? 1 : 0);
            assertEquals(most, ticks.size(), degrees + " at " + ticks);
            int expected = SPIN.hitsFrom() + (int) Math.floor((degrees + 180) / 60);
            assertTrue(ticks.contains(expected), degrees + " at " + ticks);
        }
    }

    @ParameterizedTest
    @EnumSource(SparringMove.class)
    void everyMoveOfTheDummyIsFair(SparringMove sparring) {
        BeastMove move = sparring.move();
        assertTrue(move.lockFrom() + 5 <= move.hitsFrom(), "time to step aside after it stops turning");
        assertTrue(move.hitsTo() < move.ticks(), "it ends after the blow");
        assertTrue(move.hitsFrom() >= 20, "announced for a second");
        // The safe part of a roll lasts five ticks.
        assertTrue(IntStream.rangeClosed(0, move.ticks()).filter(tick -> hurts(move, tick, 0, 2, RADIUS)).count() <= 3);
        assertEquals(sparring == SparringMove.CRUSH, move.heavy());
    }

    @ParameterizedTest
    @CsvSource({"CYCLE, SLAM SLAM SPIN SLAM CRUSH SLAM SLAM SPIN", "NORMAL, SLAM SLAM SPIN SLAM SLAM SPIN SLAM SLAM",
            "HEAVY, CRUSH CRUSH CRUSH CRUSH CRUSH CRUSH CRUSH CRUSH"})
    void programsStartOver(SparringProgram program, String moves) {
        assertEquals(moves, IntStream.range(0, 8).mapToObj(step -> program.at(step).name()).collect(Collectors.joining(" ")));
    }

    @Test
    void programsFollowEachOther() {
        assertEquals(List.of(SparringProgram.IDLE, SparringProgram.NORMAL, SparringProgram.HEAVY, SparringProgram.CYCLE),
                Stream.of(SparringProgram.values()).map(SparringProgram::next).toList());
        assertTrue(SparringProgram.IDLE.moves().isEmpty());
    }

    @ParameterizedTest
    @CsvSource({"HEAD, 1.5, true, false", "BODY, 1, false, false", "ARM, 0.6, false, true"})
    void partsAreWeakOrHard(BodyPart part, float multiplier, boolean weak, boolean hard) {
        assertEquals(multiplier, part.multiplier());
        assertEquals(weak, part.isWeak());
        assertEquals(hard, part.isHard());
    }
}
