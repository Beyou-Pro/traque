package dev.traque;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetsTest {
    private static final String ROOT = "/assets/traque/";

    @ParameterizedTest
    @ValueSource(strings = {
            "hunters_greatsword", "hunters_greatsword_on_back", "ember_greatsword", "ember_greatsword_on_back", "keen_greatsword",
            "keen_greatsword_on_back", "tide_greatsword", "tide_greatsword_on_back", "storm_greatsword", "storm_greatsword_on_back",
            "frost_greatsword", "frost_greatsword_on_back", "void_greatsword", "void_greatsword_on_back", "whetstone", "training_dummy", "sparring_dummy"
    })
    void itemModelsOnlyUseFilesThatExist(String name) throws IOException {
        JsonObject model = json("models/item/" + name + ".json");
        if (model.has("textures")) {
            model.getAsJsonObject("textures").asMap().values().forEach(texture -> requireOurs(texture.getAsString(), "textures/", ".png"));
        }
        if (model.has("overrides")) {
            model.getAsJsonArray("overrides").forEach(override ->
                    requireOurs(override.getAsJsonObject().get("model").getAsString(), "models/", ".json"));
        }
    }

    @Test
    void frenchAndEnglishNameTheSameThings() throws IOException {
        JsonObject english = json("lang/en_us.json");
        assertTrue(english.has("item.traque.hunters_greatsword"));
        assertEquals(english.keySet(), json("lang/fr_fr.json").keySet());
    }

    private static void requireOurs(String id, String folder, String extension) {
        if (id.startsWith("traque:")) {
            String path = folder + id.substring("traque:".length()) + extension;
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
