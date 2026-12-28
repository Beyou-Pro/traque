package dev.wyverncraft.client;

import dev.wyverncraft.Wyverncraft;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArmourModelTest {
    private static final Map<String, List<String>> COVERED = Map.of("helmet", List.of("head"), "chest", List.of("body", "right_arm", "left_arm"),
            "belt", List.of("body"), "leggings", List.of("right_leg", "left_leg"), "boots", List.of("right_leg", "left_leg"),
            "gloves", List.of("right_arm", "left_arm"));

    /** The model asks for bones by name: one renamed in the script would leave the piece unseen. */
    @Test
    void theGeometryHasEveryBone() {
        var boxes = Geometry.read(Wyverncraft.id("armour")).bakeRoot();
        COVERED.forEach((shape, covered) -> {
            assertEquals(covered.size(), covered.stream().filter(part -> !boxes.getChild(shape + "_" + part).isEmpty()).count(), shape);
            assertEquals(covered.size(), ArmourModel.PARTS.stream().filter(part -> boxes.hasChild(shape + "_" + part)).count(), shape);
        });
    }
}
