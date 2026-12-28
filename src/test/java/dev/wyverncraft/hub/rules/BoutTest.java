package dev.wyverncraft.hub.rules;

import dev.wyverncraft.hub.rules.Bout.Phase;
import dev.wyverncraft.hub.rules.Bout.Side;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoutTest {
    private static Bout pulling() {
        var bout = new Bout();
        ticks(bout, Bout.COUNTDOWN_TICKS);
        assertEquals(Phase.PULLING, bout.phase());
        return bout;
    }

    private static void ticks(Bout bout, int count) {
        for (int i = 0; i < count; i++) {
            bout.tick();
        }
    }

    @Test
    void pressesBeforeTheEndOfTheCountdownAreLost() {
        var bout = new Bout();
        for (int i = 1; i < Bout.COUNTDOWN_TICKS; i++) {
            assertFalse(bout.press(Side.FIRST));
            bout.tick();
        }
        assertEquals(Phase.COUNTDOWN, bout.phase());
        bout.tick();
        assertEquals(0, bout.balance());
        assertEquals(Bout.PULLING_TICKS, bout.left());
        assertTrue(bout.press(Side.FIRST));
    }

    @Test
    void eachPressPullsByOne() {
        var bout = pulling();
        bout.press(Side.FIRST);
        bout.tick();
        assertEquals(1, bout.balance());
        ticks(bout, 5);
        bout.press(Side.SECOND);
        ticks(bout, 5);
        bout.press(Side.SECOND);
        bout.tick();
        assertEquals(-1, bout.balance());
    }

    @Test
    void aProgramThatClicksGainsNothingOverAFastHuman() {
        var bout = pulling();
        int program = 0, human = 0;
        for (int tick = 0; tick < 100; tick++) {
            for (int i = 0; i < 50; i++) {
                program += bout.press(Side.FIRST) ? 1 : 0;
            }
            human += tick % 2 == 0 && bout.press(Side.SECOND) ? 1 : 0;
            bout.tick();
        }
        assertEquals(5 * Bout.MOST_PER_SECOND, program);
        assertEquals(program, human);
        assertEquals(0, bout.balance());
    }

    /** Two or three messages often arrive together after a small delay of the network. */
    @Test
    void aFewPressesMayComeTogether() {
        var bout = pulling();
        ticks(bout, 20);
        int counted = 0;
        for (int i = 0; i < 10; i++) {
            counted += bout.press(Side.FIRST) ? 1 : 0;
        }
        assertEquals(Bout.TOGETHER, counted);
    }

    @ParameterizedTest
    @EnumSource(Side.class)
    void fullTiltEndsIt(Side side) {
        var bout = pulling();
        int ticks = 0;
        while (bout.phase() == Phase.PULLING) {
            bout.press(side);
            bout.tick();
            ticks++;
        }
        assertEquals(side, bout.winner());
        assertEquals(Bout.FULL_TILT, Math.abs(bout.balance()));
        assertEquals(20 * Bout.FULL_TILT / Bout.MOST_PER_SECOND, ticks, 2);
        assertFalse(bout.press(side));
    }

    @Test
    void whoeverIsAheadWinsWhenTheTimeIsUp() {
        var bout = pulling();
        bout.press(Side.SECOND);
        ticks(bout, Bout.PULLING_TICKS - 1);
        assertEquals(Phase.PULLING, bout.phase());
        bout.tick();
        assertEquals(Phase.OVER, bout.phase());
        assertEquals(Side.SECOND, bout.winner());
    }

    @Test
    void aTieIsADraw() {
        var bout = pulling();
        bout.press(Side.SECOND);
        bout.press(Side.FIRST);
        ticks(bout, Bout.PULLING_TICKS);
        assertEquals(Phase.OVER, bout.phase());
        assertNull(bout.winner());
    }

    /** One press in the last tick for each: the order they are read in must not matter. */
    @Test
    void thePressesOfATickCountTogether() {
        var bout = pulling();
        while (bout.balance() < Bout.FULL_TILT - 1) {
            bout.press(Side.FIRST);
            bout.tick();
        }
        ticks(bout, 4);
        bout.press(Side.FIRST);
        bout.press(Side.SECOND);
        bout.tick();
        assertEquals(Phase.PULLING, bout.phase());
        assertEquals(Bout.FULL_TILT - 1, bout.balance());
    }

    @Test
    void givingUpLosesButNotAfterTheEnd() {
        var bout = new Bout();
        bout.forfeit(Side.FIRST);
        assertEquals(Side.SECOND, bout.winner());
        bout.forfeit(Side.SECOND);
        assertEquals(Side.SECOND, bout.winner());
    }

    // The computer

    private static int presses(Rival rival, int ticks) {
        int count = 0;
        for (int i = 0; i < ticks; i++) {
            count += rival.tick() ? 1 : 0;
        }
        return count;
    }

    @ParameterizedTest
    @EnumSource(Rival.Level.class)
    void theRivalKeepsItsSpeedButNotEverySecond(Rival.Level level) {
        var rival = new Rival(level, new Random(4));
        assertEquals(level.speed, presses(rival, 20 * 600) / 600f, level.speed * 0.1f);
        int least = Integer.MAX_VALUE, most = 0;
        for (int second = 0; second < 60; second++) {
            int now = presses(rival, 20);
            least = Math.min(least, now);
            most = Math.max(most, now);
        }
        assertTrue(most - least >= 2, least + " to " + most);
        assertTrue(most <= Bout.MOST_PER_SECOND, "as a human: " + most);
    }

    @Test
    void itGetsHarderAfterEachWinInARow() {
        assertEquals(Rival.Level.EASY, Rival.Level.after(0));
        assertEquals(Rival.Level.MEDIUM, Rival.Level.after(1));
        assertEquals(Rival.Level.HARD, Rival.Level.after(2));
        assertEquals(Rival.Level.HARD, Rival.Level.after(50));
    }
}
