package dev.wyverncraft.combat.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AimingTest {
    /** As in the game: 0 looks to +z, 90 to -x. */
    @ParameterizedTest
    @CsvSource({"0, 3, 0", "-3, 0, 90", "3, 0, -90", "-2, 2, 45", "2, -2, -135"})
    void theYawToAPart(double x, double z, float yaw) {
        assertEquals(yaw, Aiming.yaw(x, z, 12), 1e-3);
    }

    @Test
    void theLookDecidesFromTooFarOrRightUnder() {
        assertEquals(12, Aiming.yaw(0, Aiming.GUIDES_WITHIN + 0.1, 12));
        assertEquals(0, Aiming.yaw(0, Aiming.GUIDES_WITHIN - 0.1, 12), 1e-3);
        assertEquals(12, Aiming.yaw(0.1, 0.1, 12));
        assertEquals(12, Aiming.yaw(0, 0, 12));
    }

    @Test
    void aStepNeverEndsPastThePart() {
        assertEquals(0.36, Aiming.step(0.36, 5));
        assertEquals(0.2, Aiming.step(0.36, 1.2), 1e-9);
        assertEquals(0, Aiming.step(0.36, 0.4));
        double left = 4;
        for (int i = 0; i < 100; i++) left -= Aiming.step(0.36, left);
        assertEquals(1, left, 1e-9);
    }
}
