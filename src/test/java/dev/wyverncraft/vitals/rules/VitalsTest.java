package dev.wyverncraft.vitals.rules;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VitalsTest {
    @Test
    void halfOfABlowComesBackAfterThreeSecondsOnePointPerSecond() {
        RedHealth red = RedHealth.NONE.hit(5, 5);
        assertEquals(new RedHealth(2.5f, 60), red);
        StringBuilder healed = new StringBuilder();
        for (int tick = 1; tick <= 200; tick++) {
            if (red.healed() > 0) {
                healed.append(tick).append(':').append(red.healed()).append(' ');
            }
            red = red.tick();
        }
        assertEquals("61:1.0 81:1.0 101:0.5 ", healed.toString());
        assertEquals(RedHealth.NONE, red);
    }

    @Test
    void anotherBlowAddsUpAndStartsTheWaitAgain() {
        RedHealth red = RedHealth.NONE.hit(20, 20);
        for (int tick = 0; tick < 50; tick++) {
            red = red.tick();
        }
        assertEquals(new RedHealth(15, 60), red.hit(10, 30));
        assertSame(red, red.hit(0, 20), "all of it was absorbed");
    }

    @Test
    void neverMoreThanWhatIsMissing() {
        assertEquals(3, RedHealth.NONE.hit(40, 3).amount());
        assertEquals(new RedHealth(4, 60), RedHealth.NONE.hit(20, 20).clip(4), "healed otherwise");
        assertEquals(RedHealth.NONE, RedHealth.NONE.hit(20, 20).clip(0));
        assertEquals(RedHealth.NONE, new RedHealth(Float.NaN, 5));
    }

    @Test
    void anotherMealOnlyMakesItLonger() {
        assertEquals(60000, Vitals.RESTED.withMeal(60000).mealTicks());
        assertEquals(84000, Vitals.RESTED.withMeal(60000).withMeal(84000).mealTicks());
        assertEquals(84000, Vitals.RESTED.withMeal(84000).withMeal(60000).mealTicks());
        assertEquals(59999, Vitals.RESTED.withMeal(60000).tick().mealTicks());
        assertEquals(Vitals.RESTED, Vitals.RESTED.tick());
    }

    @Test
    void theStaminaWearsEveryFiveMinutesOfHunting() {
        Vitals vitals = Vitals.RESTED;
        for (int tick = 1; tick <= 12000; tick++) {
            vitals = vitals.engage();
            assertEquals(tick % 6000 == 0, vitals.isWearing(), "tick " + tick);
            vitals = vitals.tick();
        }
    }

    @Test
    void theClockWaitsOutOfTheHunt() {
        Vitals vitals = Vitals.RESTED.engage();
        for (int tick = 0; tick < 200; tick++) {
            vitals = vitals.tick();
        }
        // Ten seconds after the last look of the beast, it stops.
        assertEquals(new Vitals(RedHealth.NONE, 0, 200, 0), vitals);
        assertFalse(vitals.isWearing());
        assertEquals(vitals, vitals.tick());
        Vitals almost = new Vitals(RedHealth.NONE, 0, 5999, 0);
        assertFalse(almost.isWearing());
        assertTrue(almost.engage().isWearing());
    }
}
