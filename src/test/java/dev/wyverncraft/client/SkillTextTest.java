package dev.wyverncraft.client;

import dev.wyverncraft.armour.rules.SkillParameter;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTextTest {
    @ParameterizedTest
    @CsvSource({
        "RAW, 5, +5, ''", "RESISTANCE, -3, -3, ''", "AFFINITY, 10, +10, percent", "RAW_FACTOR, 1.02, +2, percent", "FIXED_COST, 0.9, -10, percent",
        "POISON_TIME, 0, -100, percent", "HUNT_WEAR, 0.6667, -33, percent", "EDGE_KEPT, 100, 100, percent", "SOFTENING, 25, 25, percent",
        "GUARD_UP, 0.3, -30, percent", "CRITICAL, 0.03, x1.28, ''", "CRITICAL_ELEMENT, 0.21, x1.21, ''", "SHARPENING_SAVED, 20, -1, seconds",
        "RISE_SAVED, 6, -0.3, seconds", "ROLL_SAFE, 1, +0.05, seconds", "SECONDS, 90, 90, seconds", "ELEMENT, 200, +200, ''",
    })
    void valuesAreReadInTheirUnit(SkillParameter parameter, float value, String number, String unit) {
        var shown = SkillText.value(parameter, value);
        if (unit.isEmpty()) {
            assertEquals(number, shown.getString());
        } else {
            var contents = (TranslatableContents) shown.getContents();
            assertEquals("skills.wyverncraft." + unit, contents.getKey());
            assertEquals(number, contents.getArgs()[0]);
        }
    }
}
