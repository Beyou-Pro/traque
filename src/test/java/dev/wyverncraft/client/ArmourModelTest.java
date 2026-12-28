package dev.wyverncraft.client;

import com.google.gson.JsonParser;
import dev.wyverncraft.Wyverncraft;
import dev.wyverncraft.armour.Look;
import net.minecraft.world.item.Items;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

    /** An addon without its file: the error says which, and the game goes on. */
    @Test
    void aBadFileIsNamedAndTheGameGoesOn() {
        var missing = Look.of(Wyverncraft.id("nothing"));
        String error = assertThrows(IllegalArgumentException.class, () -> ArmourModel.read(missing, "helmet")).getMessage();
        assertTrue(error.contains("assets/wyverncraft/geometry/armour/nothing.json"), error);
        var bare = new Look(Wyverncraft.id("corvalith"), missing.texture());
        error = assertThrows(IllegalArgumentException.class, () -> ArmourModel.read(bare, "helmet")).getMessage();
        assertTrue(error.contains("helmet_") && error.contains("assets/wyverncraft/geometry/corvalith.json"), error);
        assertTrue(ArmourModel.of(Items.STICK, missing, "helmet").head.isEmpty(), "nothing to draw");
    }

    @ParameterizedTest
    @ValueSource(strings = {"edge_surveyor", "flood_warden", "ember_tiler", "spore_watcher", "corvalith"})
    void everySetOfOursIsRight(String set) {
        List.of("helmet", "chest", "belt", "leggings", "boots").forEach(shape -> ArmourModel.read(Look.of(Wyverncraft.id(set)), shape));
    }

    /** The unit tests run without the example addon: only its file is read here. */
    @Test
    void theShapeOfTheExampleBecomesAModel() throws IOException {
        var file = Path.of(System.getProperty("wyverncraft.example"), "../resources/assets/huntaddon/geometry/armour/bramble.json");
        var boxes = Geometry.read(JsonParser.parseString(Files.readString(file)).getAsJsonObject()).bakeRoot();
        COVERED.forEach((shape, covered) -> {
            if (!shape.equals("gloves")) {
                covered.forEach(part -> assertFalse(boxes.getChild(shape + "_" + part).isEmpty(), shape + "_" + part));
            }
        });
    }
}
