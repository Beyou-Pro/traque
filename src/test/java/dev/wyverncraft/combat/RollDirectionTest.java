package dev.wyverncraft.combat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class RollDirectionTest {
    @ParameterizedTest
    @CsvSource({"0,0", "NaN,0", "0,NaN", "NaN,NaN", "Infinity,0", "0,-Infinity", "1,1", "50,0", "0.5,0", "3.4e38,3.4e38"})
    void refusesAnythingButAUnitVector(float x, float z) {
        assertNull(Rolls.direction(x, z));
    }

    @Test
    void cleansRoundingErrors() {
        assertEquals(1, Rolls.direction(0.6001f, 0.8001f).length(), 1e-9);
    }
}
