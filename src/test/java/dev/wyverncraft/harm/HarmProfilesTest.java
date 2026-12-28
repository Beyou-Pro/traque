package dev.wyverncraft.harm;

import com.google.gson.JsonParser;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What data packs may write. */
class HarmProfilesTest {
    private static DataResult<HarmProfile> read(String json) {
        return HarmProfiles.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')));
    }

    @Test
    void whatIsLeftOutIsPhysicalAndCannotBeBlocked() {
        assertEquals(HarmProfile.UNKNOWN, read("{}").getOrThrow());
        assertEquals(1, HarmProfile.UNKNOWN.physical());
        assertEquals(5, HarmProfile.UNKNOWN.scale());
        HarmProfile mixed = read("{'elements': {'fire': 0.5, 'void': 0.125}, 'fixed': 0.25, 'blocking': 'guard_up', 'impact': 30, 'firm': true}").getOrThrow();
        assertEquals(new HarmProfile(5, Map.of(Element.FIRE, 0.5f, Element.VOID, 0.125f), 0.25f, false, HarmProfile.Blocking.GUARD_UP, 30, true, false), mixed);
        assertEquals(0.125f, mixed.physical());
    }

    @ParameterizedTest
    @ValueSource(strings = {"{'elements': {'fire': 0.8}, 'fixed': 0.3}", "{'fixed': 2}", "{'elements': {'steam': 1}}", "{'blocking': 'sometimes'}",
            "{'scale': -1}"})
    void wrongProfilesAreRefused(String json) {
        assertTrue(read(json).isError(), json);
    }

    @Test
    void aBlowCanHaveSeveralElements() {
        HarmProfile blow = HarmProfile.blow(20).with(Element.FIRE, 0.5f).with(Element.VOID, 0.25f);
        assertEquals(Map.of(Element.FIRE, 0.5f, Element.VOID, 0.25f), blow.elements());
        assertEquals(0.25f, blow.physical());
        assertEquals(0.125f, blow.with(Element.FIRE, 0.125f).elements().get(Element.FIRE), "said again, it replaces");
    }

    @Test
    void oursAreAllRight() throws IOException {
        try (var stream = HarmProfilesTest.class.getResourceAsStream("/data/wyverncraft/data_maps/damage_type/harm.json")) {
            assertNotNull(stream);
            var values = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("values");
            for (var entry : values.entrySet()) {
                var profile = HarmProfiles.CODEC.parse(JsonOps.INSTANCE, entry.getValue());
                assertTrue(profile.isSuccess(), entry::getKey);
            }
        }
    }
}
