package dev.wyverncraft.damage;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.beast.rules.BodyPart;
import dev.wyverncraft.damage.rules.Edge;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.WeaponStats;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What players and data packs may write. */
class DataTest {
    private static final WeaponStats EMBER =
            new WeaponStats(90, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 300)), 0);

    private static <T> DataResult<T> read(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')));
    }

    @Test
    void statsAreWrittenAndReadBack() {
        var written = Weapons.CODEC.encodeStart(JsonOps.INSTANCE, EMBER).getOrThrow();
        assertEquals(JsonParser.parseString("{\"raw\": 90, \"element\": {\"type\": \"fire\", \"value\": 300}}").toString(),
                written.toString().replace(".0", ""));
        assertEquals(EMBER, Weapons.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
        assertEquals(Weapons.ORDINARY, read(Weapons.CODEC, "{'raw': 100}").getOrThrow());
        for (var stats : new WeaponStats[] {EMBER, new WeaponStats(1.5f, PhysicalType.PIERCING, Optional.empty(), -30)}) {
            var buffer = Unpooled.buffer();
            Weapons.STREAM_CODEC.encode(buffer, stats);
            assertEquals(stats, Weapons.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{'raw': -1}", "{'raw': 1e60}", "{'raw': 'NaN'}", "{'raw': 90, 'type': 'magic'}", "{'raw': 90, 'affinity': 1e60}",
            "{'raw': 90, 'element': {'type': 'fire', 'value': -5}}", "{'raw': 90, 'element': {'type': 'steam', 'value': 5}}"})
    void wrongStatsAreRefused(String json) {
        assertTrue(read(Weapons.CODEC, json).isError(), json);
    }

    @Test
    void edgesAreWrittenAndReadBack() {
        var edge = new Edge(List.of(30, 0, 40));
        assertEquals("[30,0,40]", Weapons.EDGE_CODEC.encodeStart(JsonOps.INSTANCE, edge).getOrThrow().toString());
        assertEquals(edge, read(Weapons.EDGE_CODEC, "[30, 0, 40]").getOrThrow());
        var buffer = Unpooled.buffer();
        Weapons.EDGE_STREAM_CODEC.encode(buffer, edge);
        assertEquals(edge, Weapons.EDGE_STREAM_CODEC.decode(buffer));
        assertEquals(0, buffer.readableBytes());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"[] | 1 to 6", "[0, 0] | not all 0", "[5, -1] | -1", "[1, 1, 1, 1, 1, 1, 1] | 1 to 6",
            "[2000000000, 2000000000] | 2000000000", "[\"a\"] | a number"})
    void wrongEdgesAreRefusedClearly(String json, String named) {
        var error = read(Weapons.EDGE_CODEC, json).error().orElseThrow();
        assertTrue(error.message().contains(named), error.message());
    }

    @Test
    void notANumberIsRefused() {
        for (float wrong : new float[] {Float.NaN, Float.POSITIVE_INFINITY}) {
            assertTrue(Weapons.CODEC.encodeStart(JsonOps.INSTANCE, new WeaponStats(wrong, PhysicalType.SEVERING, Optional.empty(), 0)).isError());
        }
    }

    @ParameterizedTest
    @CsvSource({"250, 100", "-101, -100", "40, 40"})
    void affinityIsClamped(float written, float read) {
        assertEquals(read, read(Weapons.CODEC, "{'raw': 1, 'affinity': " + written + "}").getOrThrow().affinity());
    }

    @Test
    void ourZonesAreRight() throws Exception {
        try (var stream = DataTest.class.getResourceAsStream("/data/wyverncraft/data_maps/entity_type/hit_zones.json")) {
            var values = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("values");
            var sparring = Zones.CODEC.parse(JsonOps.INSTANCE, values.get("wyverncraft:sparring_dummy")).getOrThrow();
            assertEquals(30, sparring.get(BodyPart.HEAD).of(Element.FIRE));
            assertEquals(30, sparring.get(BodyPart.ARM).of(PhysicalType.CRUSHING));
            assertEquals(sparring, Zones.CODEC.parse(JsonOps.INSTANCE, Zones.CODEC.encodeStart(JsonOps.INSTANCE, sparring).getOrThrow()).getOrThrow());
            assertTrue(Zones.CODEC.parse(JsonOps.INSTANCE, values.get("wyverncraft:training_dummy")).isSuccess());
        }
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {"{'wing': {'fire': 5}} | wing", "{'head': {'steam': 5}} | steam", "{'head': {'fire': 101}} | 101",
            "{'body': {'severing': -1}} | -1", "{'body': {'severing': 'a lot'}} | a number"})
    void wrongZonesAreRefusedClearly(String json, String named) {
        var error = read(Zones.CODEC, json).error().orElseThrow();
        assertTrue(error.message().toLowerCase().contains(named), error.message());
    }
}
