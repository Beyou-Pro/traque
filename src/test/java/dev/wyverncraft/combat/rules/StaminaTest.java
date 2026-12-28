package dev.wyverncraft.combat.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StaminaTest {
    @Test
    void refillsAfterThePauseAtTwentyFivePerSecond() {
        Stamina stamina = Stamina.FULL.spend(60);
        for (int tick = 0; tick < 20; tick++) {
            stamina = stamina.tick(false, 1);
            assertEquals(40, stamina.current());
        }
        stamina = stamina.tick(false, 1);
        assertEquals(41.25f, stamina.current());
        for (int tick = 1; tick < 20; tick++) {
            stamina = stamina.tick(false, 1);
        }
        assertEquals(65, stamina.current());
    }

    @Test
    void anotherExpenseStartsThePauseAgain() {
        Stamina stamina = Stamina.FULL.spend(10).tick(false, 1).tick(false, 1);
        assertEquals(18, stamina.pause());
        assertEquals(new Stamina(80, 100, 100, 20), stamina.spend(10));
        assertEquals(stamina, stamina.spend(0));
    }

    @Test
    void isOnlyFullOnceThePauseIsOver() {
        assertTrue(Stamina.FULL.isFull());
        assertFalse(new Stamina(100, 100, 100, 1).isFull());
        assertTrue(new Stamina(100, 100, 100, 1).tick(false, 1).isFull());
        assertTrue(new Stamina(50, 50, 100, 0).isFull());
    }

    /** 150 with a meal, then 25 less every time, never under 25. */
    @Test
    void huntingWearsTheCapDownToTheFloor() {
        Stamina stamina = Stamina.FULL.meal();
        for (float cap : new float[] {125, 100, 75, 50, 25, 25}) {
            stamina = stamina.tire();
            assertEquals(new Stamina(cap, cap, 150, 0), stamina);
        }
        // Enough for one roll, and it never refills further.
        assertEquals(25, stamina.tick(false, 1).current());
    }

    @ParameterizedTest
    @CsvSource({"40, 50, 65, 75", "50, 50, 75, 75", "60, 90, 85, 100", "100, 100, 100, 100"})
    void aRationGivesOneStepBackWithinTheBounds(float current, float cap, float newCurrent, float newCap) {
        assertEquals(new Stamina(newCurrent, newCap, 100, 0), new Stamina(current, cap, 100, 0).ration());
    }

    @Test
    void aMealRaisesTheCapAndFillsIt() {
        assertEquals(new Stamina(150, 150, 150, 0), new Stamina(10, 25, 100, 12).meal());
    }

    @Test
    void theEndOfTheMealOnlyTakesWhatIsAboveTheBase() {
        assertEquals(new Stamina(100, 100, 100, 0), Stamina.FULL.meal().mealOver());
        assertEquals(new Stamina(60, 100, 100, 5), new Stamina(60, 125, 150, 5).mealOver());
        assertEquals(new Stamina(60, 75, 100, 5), new Stamina(60, 75, 150, 5).mealOver());
    }

    @Test
    void nonsenseIsBroughtBackWithinTheBounds() {
        assertEquals(new Stamina(0, 25, 100, 0), new Stamina(Float.NaN, Float.NaN, Float.NaN, -3));
        assertEquals(new Stamina(150, 150, 150, 20), new Stamina(1e9f, 1e9f, 1e9f, 1000));
    }

    @ParameterizedTest
    @CsvSource({"0, WEAK", "25, WEAK", "25.1, MEDIUM", "50, MEDIUM", "50.1, STRONG", "100, STRONG"})
    void bothThresholdsOfTheGuardAreInclusive(float impact, GuardReaction reaction) {
        assertEquals(reaction, new GuardStrength(25, 50).against(impact));
    }

    @ParameterizedTest
    @CsvSource({"WEAK, 10, 0", "MEDIUM, 25, 0.1", "STRONG, 40, 0.2"})
    void reactions(GuardReaction reaction, float cost, float through) {
        assertEquals(cost, reaction.cost);
        assertEquals(through, reaction.through);
    }

    @ParameterizedTest
    @CsvSource({"WEAK, WEAK", "MEDIUM, MEDIUM", "STRONG, MEDIUM"})
    void aPerfectGuardIsWeakUnlessTheAttackIsFirm(GuardReaction ordinary, GuardReaction firm) {
        assertEquals(GuardReaction.WEAK, ordinary.perfected(false));
        assertEquals(firm, ordinary.perfected(true));
    }

    @Test
    void whatComesBackAtOnceDoesNotEndThePause() {
        assertEquals(new Stamina(60, 100, 100, 12), new Stamina(50, 100, 100, 12).restore(10));
        assertEquals(new Stamina(75, 75, 100, 0), new Stamina(70, 75, 100, 0).restore(10), "never above the cap");
    }
}
