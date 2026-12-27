package dev.wyverncraft.armour;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.damage.rules.Element;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What players and data packs may write. */
class ArmourDataTest {
    private static final ArmourPiece PIECE = new ArmourPiece(12, Map.of(Element.ICE, 3, Element.FIRE, -8),
            Map.of("wyverncraft:attack", 2), Optional.of("wyverncraft:wayfarer"));

    private static <T> DataResult<T> read(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')));
    }

    @Test
    void piecesAreWrittenAndReadBack() {
        var written = Armour.CODEC.encodeStart(JsonOps.INSTANCE, PIECE).getOrThrow();
        assertEquals("{\"defence\":12,\"resistances\":{\"fire\":-8,\"ice\":3},\"skills\":{\"wyverncraft:attack\":2},\"set\":\"wyverncraft:wayfarer\"}",
                written.toString());
        assertEquals(PIECE, Armour.CODEC.parse(JsonOps.INSTANCE, written).getOrThrow());
        for (var piece : List.of(PIECE, new ArmourPiece(0, Map.of(), Map.of(), Optional.empty()))) {
            var buffer = Unpooled.buffer();
            Armour.STREAM_CODEC.encode(buffer, piece);
            assertEquals(piece, Armour.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"{'defence': -1}", "{'defence': 5000}", "{'resistances': {'fire': 101}}", "{'resistances': {'steam': 5}}",
            "{'skills': {'wyverncraft:attack': 0}}", "{'skills': {'Not An Id': 1}}", "{'set': 'Not An Id'}"})
    void wrongPiecesAreRefused(String json) {
        assertTrue(read(Armour.CODEC, json).isError(), json);
    }

    @Test
    void setsAndSkills() {
        var set = read(Armour.SET_CODEC, "{'bonuses': [{'pieces': 4, 'skills': {'a:b': 2}}, {'pieces': 2, 'skills': {'a:b': 1}}]}").getOrThrow();
        assertEquals(List.of(2, 4), set.bonuses().stream().map(ArmourSet.Bonus::pieces).toList());
        assertTrue(read(Armour.SET_CODEC, "{'bonuses': [{'pieces': 1, 'skills': {'a:b': 2}}]}").isError(), "one piece is no set");
        assertTrue(read(Armour.SKILL_CODEC, "{}").isError(), "a skill needs a highest level");
    }

    @Test
    void ourFilesAreRight() throws Exception {
        assertEquals(7, file(Armour.SKILL_CODEC, "skill/attack").maxLevel());
        assertEquals(List.of(), file(Armour.SET_CODEC, "armour_set/wayfarer").bonuses(), "no bonus for now");
    }

    private static <T> T file(Codec<T> codec, String name) throws Exception {
        try (var stream = ArmourDataTest.class.getResourceAsStream("/data/wyverncraft/wyverncraft/" + name + ".json")) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))).getOrThrow();
        }
    }
}
