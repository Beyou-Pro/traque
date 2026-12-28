package dev.wyverncraft.client;

import dev.wyverncraft.armour.rules.SkillParameter;
import net.minecraft.network.chat.contents.TranslatableContents;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SkillTextTest {
    @ParameterizedTest
    @CsvSource({
        "raw, 5, +5, ''", "resistance, -3, -3, ''", "affinity, 10, +10, percent", "raw_factor, 1.02, +2, percent", "fixed_cost, 0.9, -10, percent",
        "poison_time, 0, -100, percent", "hunt_wear, 0.6667, -33, percent", "edge_kept, 100, 100, percent", "softening, 25, 25, percent",
        "guard_up, 0.3, -30, percent", "critical, 0.03, x1.28, ''", "critical_element, 0.21, x1.21, ''", "sharpening_saved, 20, -1, seconds",
        "rise_saved, 6, -0.3, seconds", "roll_safe, 1, +0.05, seconds", "seconds, 90, 90, seconds", "element, 200, +200, ''",
    })
    void valuesAreReadInTheirUnit(String parameter, float value, String number, String unit) {
        var shown = SkillText.value(SkillParameter.of(parameter), value);
        if (unit.isEmpty()) {
            assertEquals(number, shown.getString());
        } else {
            var contents = (TranslatableContents) shown.getContents();
            assertEquals("skills.wyverncraft." + unit, contents.getKey());
            assertEquals(number, contents.getArgs()[0]);
        }
    }
}
