package dev.wyverncraft.armour.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ProtectionTest {
    @ParameterizedTest
    @CsvSource({"0, 1", "37, 0.6838", "80, 0.5", "160, 0.3333", "240, 0.25", "-10, 1"})
    void defenceHelpsLessAndLess(int defence, float through) {
        assertEquals(through, Protection.defence(defence), 1e-4);
    }

    @ParameterizedTest
    @CsvSource({"0, 1", "15, 0.85", "-10, 1.1", "75, 0.25", "100, 0.25", "-100, 2", "-300, 2"})
    void resistanceGoesBothWays(int resistance, float through) {
        assertEquals(through, Protection.resistance(resistance), 1e-6);
    }

    @Test
    void bothMultiply() {
        assertEquals(0.5f * 0.75f, Protection.of(80, 25, 1), 1e-6);
        assertEquals(0.5f, Protection.of(80, 25, 0), 1e-6, "no element in the blow");
        assertEquals(0.5f * 0.875f, Protection.of(80, 25, 0.5f), 1e-6, "half of it");
        assertTrue(Protection.of(1000, 100, 1) > 0, "something always goes through");
    }

    @Test
    void attackStrengthens() {
        assertEquals(1, SkillEffects.attack(0));
        assertEquals(1.21f, SkillEffects.attack(7), 1e-6);
    }
}
