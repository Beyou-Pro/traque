package dev.wyverncraft.hub.folk.rules;

import dev.wyverncraft.hub.folk.rules.Order.Answer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FolkRulesTest {
    @ParameterizedTest
    @EnumSource(Dish.class)
    void aDishNeedsItsWholePrice(Dish dish) {
        assertEquals(Answer.TOO_POOR, Order.answer(dish, false, false, dish.price - 1));
        assertEquals(Answer.ACCEPTED, Order.answer(dish, false, false, dish.price));
        // What a contract gives at most.
        assertTrue(dish.price >= 1 && dish.price <= 3);
    }

    @Test
    void oneOrderAtATime() {
        assertEquals(Answer.ALREADY_ORDERED, Order.answer(Dish.CAMP_MEAL, true, false, 64));
        assertEquals(Answer.ALREADY_ORDERED, Order.answer(Dish.CAMP_MEAL, true, true, 64));
        assertEquals(Answer.COOK_BUSY, Order.answer(Dish.CAMP_MEAL, false, true, 64));
    }

    @Test
    void cookingTakesThreeSeconds() {
        Order order = Order.of(Dish.FISH_SOUP);
        for (int i = 0; i < 60; i++) {
            assertFalse(order.isReady(), "tick " + i);
            order = order.tick();
        }
        assertTrue(order.isReady());
        assertEquals(Dish.FISH_SOUP, order.dish());
    }

    /** South is 0, west 90, as everywhere in the game. */
    @Test
    void theHeadKnowsTheDirections() {
        assertEquals(0, Gaze.yaw(0, 1), 1e-3);
        assertEquals(90, Gaze.yaw(-1, 0), 1e-3);
        assertEquals(-90, Gaze.yaw(1, 0), 1e-3);
        assertTrue(Gaze.pitch(1, 2) < 0, "up");
        assertEquals(35, Gaze.pitch(-10, 1), 1e-3);
    }

    @Test
    void theHeadFollowsWithinItsReachAndComesBack() {
        assertEquals(180 + 40, settle(180, 180, -140), 1e-3, "the short way, across 180");
        assertEquals(Gaze.MOST, settle(0, 0, 100), 1e-3, "beside");
        assertEquals(0, settle(0, 60, 170), 1e-3, "behind");
        assertTrue(Gaze.turn(0, 0, 60) < 15, "not at once");
    }

    private static float settle(float body, float head, float wanted) {
        for (int i = 0; i < 40; i++) {
            head = Gaze.turn(body, head, wanted);
        }
        return head;
    }
}
