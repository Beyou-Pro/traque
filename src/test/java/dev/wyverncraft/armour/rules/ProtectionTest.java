package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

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

    /** Damage, defence and fire resistance, health taken. The profile is a blow of our own, part of it fire. */
    @ParameterizedTest
    @CsvSource({
        // amount, fire, defence, resistance, taken
        "55,  0,   37, -10, 37.6068",
        "55,  0,   34, -8,  38.5965",
        "55,  0,   0,  0,   55",
        "100, 0.2, 80, 20,  56",
        "100, 0.2, 80, -10, 62",
        "20,  1,   37, -10, 22",
        "20,  1,   37, 20,  16",
        "20,  1,   999, 100, 5",
        "0,   0.5, 10, 10,  0",
    })
    void defenceMeetsThePhysicalPartAndEachResistanceItsElement(float amount, float fire, int defence, int resistance, float taken) {
        HarmProfile harm = HarmProfile.blow(20).with(Element.FIRE, fire);
        // The resistance to another element changes nothing.
        Worn worn = new Worn(defence, Map.of(Element.FIRE, resistance, Element.ICE, -50), Map.of(), Map.of());
        assertEquals(taken, Protection.taken(amount, harm, 1, worn), 1e-4);
        assertEquals(taken / 10, Protection.taken(amount, harm, 0.1f, worn), 1e-4, "through a guard");
        assertEquals(taken, Protection.taken(amount / 5, harm.scaled(5), 1, worn), 1e-4, "in the health of the game");
    }

    @Test
    void theFixedPartGoesThroughEverythingButAGuardThatMayStopIt() {
        Worn worn = new Worn(80, Map.of(), Map.of(), Map.of());
        HarmProfile fall = new HarmProfile(5, Map.of(), 1, false, HarmProfile.Blocking.NONE, 0, false, false);
        assertEquals(20, Protection.taken(4, fall, 1, worn));
        HarmProfile half = new HarmProfile(1, Map.of(), 0.5f, false, HarmProfile.Blocking.ORDINARY, 0, false, false);
        assertEquals(5 + 2.5f, Protection.taken(10, half, 1, worn));
        assertEquals(5, Protection.taken(10, half, 0, worn));
        assertEquals(0, Protection.taken(10, new HarmProfile(1, Map.of(), 0.5f, true, HarmProfile.Blocking.ORDINARY, 0, false, false), 0, worn));
    }

    @ParameterizedTest
    @CsvSource({"2, 0, 4", "8, 2, 18", "3, 3, 9", "0, 0, 0", "-4, 0, 0"})
    void vanillaArmourCountsTwicePlusItsToughness(double armour, double toughness, int defence) {
        assertEquals(defence, Protection.vanillaDefence(armour, toughness));
    }

    @Test
    void attackStrengthens() {
        assertEquals(1, SkillEffects.attack(0));
        assertEquals(1.21f, SkillEffects.attack(7), 1e-6);
    }
}
