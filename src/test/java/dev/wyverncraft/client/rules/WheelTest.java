package dev.wyverncraft.client.rules;

import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.beast.rules.WheelPart;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WheelTest {
    private static WheelPart part(float angle) {
        return new WheelPart("part" + angle, BodyPart.BODY, angle, WheelPart.Fate.NONE);
    }

    /** Middle, top, right, bottom, left. */
    private static final List<WheelPart> FIVE = List.of(part(WheelPart.CENTRE), part(0), part(90), part(180), part(270));

    @ParameterizedTest
    @CsvSource({"0, -30, 1", "30, 0, 2", "0, 30, 3", "-30, 0, 4", "20, -25, 1", "25, -20, 2", "-25, 20, 4", "5, 5, 0", "0, 0, 0", "-9, 9, 0"})
    void theDirectionOfTheMouseChooses(double x, double y, int expected) {
        assertEquals(expected, Wheel.at(FIVE, x, y));
    }

    @Test
    void theLastPartStaysUntilTheMouseMoves() {
        var wheel = new Wheel(FIVE, 3);
        assertEquals(3, wheel.chosen());
        wheel.move(1, -1);
        assertEquals(3, wheel.chosen(), "a hand that rests");
        assertFalse(wheel.hasMoved());
        wheel.move(4, 4);
        assertEquals(0, wheel.chosen(), "in the dead zone: the body");
        assertTrue(wheel.hasMoved());
        wheel.move(0, -40);
        assertEquals(1, wheel.chosen());
    }

    /** However far the mouse went, the other side is a small movement away. */
    @Test
    void theMouseIsHeldInTheWheel() {
        var wheel = new Wheel(FIVE, 0);
        wheel.move(0, -5000);
        assertEquals(1, wheel.chosen());
        assertEquals(-1, wheel.y(), 1e-9);
        wheel.move(0, Wheel.FARTHEST);
        assertEquals(0, wheel.chosen(), "back in the middle");
        wheel.move(0, Wheel.FARTHEST);
        assertEquals(3, wheel.chosen());
    }

    @Test
    void theSameMovementInOneOrManySteps() {
        var one = new Wheel(FIVE, 0);
        one.move(24, 6);
        var many = new Wheel(FIVE, 0);
        for (int i = 0; i < 24; i++) many.move(1, 0.25);
        assertEquals(one.chosen(), many.chosen());
        assertEquals(one.x(), many.x(), 1e-9);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 6, 8, 11})
    void anyNumberOfSectorsFillsTheWheel(int count) {
        List<WheelPart> parts = new ArrayList<>();
        parts.add(part(WheelPart.CENTRE));
        for (int i = 0; i < count; i++) parts.add(part(i * 360f / count));
        double all = 0;
        for (int i = 1; i <= count; i++) {
            double[] sector = Wheel.sector(parts, i);
            all += sector[1] - sector[0];
            double middle = Math.toRadians((sector[0] + sector[1]) / 2);
            assertEquals(i, Wheel.at(parts, 30 * Math.sin(middle), -30 * Math.cos(middle)), "the middle of sector " + i);
            double edge = Math.toRadians(sector[1] - 0.5);
            assertEquals(i, Wheel.at(parts, 30 * Math.sin(edge), -30 * Math.cos(edge)), "just before the end of sector " + i);
        }
        assertEquals(360, all, 1e-6);
    }

    /** The sparring dummy has nothing at the bottom: its arms share it. */
    @Test
    void unevenPartsMeetHalfway() {
        var dummy = List.of(part(WheelPart.CENTRE), part(0), part(90), part(270));
        assertArrayEquals(new double[] {-45, 45}, Wheel.sector(dummy, 1), 1e-9);
        assertArrayEquals(new double[] {45, 180}, Wheel.sector(dummy, 2), 1e-9);
        assertArrayEquals(new double[] {180, 315}, Wheel.sector(dummy, 3), 1e-9);
    }

    @Test
    void withNothingInTheMiddleTheChoiceStays() {
        var wheel = new Wheel(List.of(part(0), part(180)), 1);
        wheel.move(0, -8);
        assertEquals(1, wheel.chosen());
        wheel.move(0, -20);
        assertEquals(0, wheel.chosen());
    }
}
