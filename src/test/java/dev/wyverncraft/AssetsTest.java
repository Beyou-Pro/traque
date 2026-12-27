package dev.wyverncraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wyverncraft.equipment.Place;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetsTest {
    private static final String ROOT = "/assets/wyverncraft/";

    @ParameterizedTest
    @ValueSource(strings = {
            "hunters_greatsword", "ember_greatsword", "keen_greatsword", "tide_greatsword", "storm_greatsword", "frost_greatsword",
            "void_greatsword", "whetstone", "hunting_ration", "hunting_potion", "camp_meal", "hearty_meal", "training_dummy", "sparring_dummy", "corvalith_spawn_egg",
            "wayfarer_helmet", "wayfarer_chestplate", "wayfarer_gloves", "wayfarer_belt", "wayfarer_leggings", "wayfarer_boots",
            "hunters_talisman", "hunters_talisman_ii", "keen_eye_jewel", "lasting_edge_jewel", "constitution_jewel", "stamina_jewel"
    })
    void itemModelsOnlyUseFilesThatExist(String name) throws IOException {
        JsonObject model = json("models/item/" + name + ".json");
        if (model.has("textures")) {
            model.getAsJsonObject("textures").asMap().values().forEach(texture -> requireOurs(texture.getAsString(), "textures/", ".png"));
        }
    }

    /** Named by the slot, which would show the purple squares of a missing texture without it. */
    @ParameterizedTest
    @EnumSource(Place.class)
    void emptySlotsHaveTheirOutline(Place place) {
        requireOurs(place.outline.toString(), "textures/", ".png");
    }

    @Test
    void theArmourHasItsTexture() {
        requireOurs("wyverncraft:entity/armour/wayfarer", "textures/", ".png");
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone", "iron", "embers"})
    void theForgeHasItsTextures(String name) throws IOException {
        String texture = json("models/block/forge.json").getAsJsonObject("textures").get(name).getAsString();
        requireOurs(texture, "textures/", ".png");
    }

    @Test
    void frenchAndEnglishNameTheSameThings() throws IOException {
        JsonObject english = json("lang/en_us.json");
        assertTrue(english.has("item.wyverncraft.hunters_greatsword"));
        assertEquals(english.keySet(), json("lang/fr_fr.json").keySet());
    }

    private static void requireOurs(String id, String folder, String extension) {
        if (id.startsWith("wyverncraft:")) {
            String path = folder + id.substring("wyverncraft:".length()) + extension;
            assertNotNull(AssetsTest.class.getResource(ROOT + path), path);
        }
    }

    private static JsonObject json(String path) throws IOException {
        try (var stream = AssetsTest.class.getResourceAsStream(ROOT + path)) {
            assertNotNull(stream, path);
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
