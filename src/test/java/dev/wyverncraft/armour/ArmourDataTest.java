package dev.wyverncraft.armour;

import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Jewel;
import dev.wyverncraft.armour.rules.Reinforcement;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.SkillFamily;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Socket;
import dev.wyverncraft.damage.rules.Element;
import io.netty.buffer.Unpooled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** What players and data packs may write. */
class ArmourDataTest {
    private static final ArmourPiece PIECE = new ArmourPiece(12, Map.of(Element.ICE, 3, Element.FIRE, -8),
            Map.of("wyverncraft:attack", 2), Optional.of("wyverncraft:wayfarer"));
    private static final ArmourPiece FULL = new ArmourPiece(1, Map.of(), Map.of(), Optional.empty(), List.of("a:b", "a:c"),
            List.of(new Socket(SkillFamily.ARMOUR, 2), new Socket(SkillFamily.WEAPON, 1)));

    private static <T> DataResult<T> read(Codec<T> codec, String json) {
        return codec.parse(JsonOps.INSTANCE, JsonParser.parseString(json.replace('\'', '"')));
    }

    @Test
    void piecesAreWrittenAndReadBack() {
        var written = ArmourData.PIECE.encodeStart(JsonOps.INSTANCE, PIECE).getOrThrow();
        assertEquals(JsonParser.parseString("{\"defence\":12,\"resistances\":{\"fire\":-8,\"ice\":3},\"skills\":{\"wyverncraft:attack\":2},\"set\":\"wyverncraft:wayfarer\"}"),
                written);
        assertEquals(PIECE, ArmourData.PIECE.parse(JsonOps.INSTANCE, written).getOrThrow());
        assertEquals(JsonParser.parseString("{\"defence\":1,\"groups\":[\"a:b\",\"a:c\"],\"sockets\":[{\"kind\":\"armour\",\"tier\":2},{\"kind\":\"weapon\",\"tier\":1}]}"),
                ArmourData.PIECE.encodeStart(JsonOps.INSTANCE, FULL).getOrThrow());
        for (var piece : List.of(PIECE, FULL, new ArmourPiece(0, Map.of(), Map.of(), Optional.empty()))) {
            var buffer = Unpooled.buffer();
            ArmourData.PIECE_STREAM.encode(buffer, piece);
            assertEquals(piece, ArmourData.PIECE_STREAM.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        }
    }

    /** Which field is wrong, then what is written. */
    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '~', value = {"defence | {'defence': -1}", "defence | {'defence': 5000}",
            "resistances | {'resistances': {'fire': 101}}", "resistances | {'resistances': {'steam': 5}}",
            "skills | {'skills': {'wyverncraft:attack': 0}}", "skills | {'skills': {'Not An Id': 1}}", "set | {'set': 'Not An Id'}",
            "groups | {'groups': ['Not An Id']}", "sockets | {'sockets': [{'kind': 'boot', 'tier': 1}]}",
            "tier | {'sockets': [{'kind': 'armour', 'tier': 4}]}"})
    void wrongPiecesAreRefused(String field, String json) {
        var error = read(ArmourData.PIECE, json).error();
        assertTrue(error.isPresent() && error.get().message().contains(field + ": "), json + " " + error);
    }

    @Test
    void setsOfBothFormats() {
        var set = read(ArmourData.SET, "{'bonuses': [{'pieces': 4, 'skills': {'a:b': 2}}, {'pieces': 2, 'skills': {'a:b': 1}}]}").getOrThrow();
        assertEquals(List.of(2, 4), set.active(5).stream().map(ArmourSet.Tier::pieces).toList(), "the first format adds up");
        assertEquals(set, again(ArmourData.SET, set));
        set = read(ArmourData.SET, "{'version': 2, 'tiers': [{'pieces': 4, 'skills': {'a:b': 2}}, {'pieces': 2, 'skills': {'a:b': 1}}]}").getOrThrow();
        assertEquals(List.of(4), set.active(5).stream().map(ArmourSet.Tier::pieces).toList(), "the second one replaces");
        assertEquals(List.of(), set.active(1));
        assertEquals(set, again(ArmourData.SET, set));
        for (var wrong : List.of("{'bonuses': [{'pieces': 1, 'skills': {'a:b': 2}}]}", "{'version': 3, 'tiers': []}", "{'version': 2}",
                "{'version': 2, 'tiers': [{'pieces': 6, 'skills': {'a:b': 2}}]}",
                "{'version': 2, 'tiers': [{'pieces': 2, 'skills': {'a:b': 2}}, {'pieces': 2, 'skills': {'a:c': 2}}]}")) {
            assertTrue(read(ArmourData.SET, wrong).isError(), wrong);
        }
        assertEquals(3, read(ArmourData.GROUP, "{'pieces': 3, 'skills': {'a:b': 1}}").getOrThrow().pieces());
        assertTrue(read(ArmourData.GROUP, "{'pieces': 6, 'skills': {'a:b': 1}}").isError());
    }

    @Test
    void skillsOfBothFormats() {
        var skill = read(ArmourData.SKILL, "{'max_level': 7}").getOrThrow();
        assertEquals(new Skill(SkillFamily.ARMOUR, Collections.nCopies(7, Map.of())), skill);
        assertEquals(skill, again(ArmourData.SKILL, skill));
        skill = read(ArmourData.SKILL, "{'family': 'weapon', 'levels': [{'affinity': 5}, {'affinity': 10, 'raw': 1}]}").getOrThrow();
        assertEquals(Map.of(Condition.ALWAYS, Map.of(SkillParameter.AFFINITY, 10f, SkillParameter.RAW, 1f)), skill.level(2));
        assertEquals(skill, again(ArmourData.SKILL, skill));
        skill = read(ArmourData.SKILL,
                "{'family': 'armour', 'levels': [{'raw': 1, 'full_health': {'raw': 2}, 'chain': {'seconds': 5, 'power': 1.5}}]}").getOrThrow();
        assertEquals(Map.of(Condition.ALWAYS, Map.of(SkillParameter.RAW, 1f), Condition.FULL_HEALTH, Map.of(SkillParameter.RAW, 2f),
                Condition.CHAIN, Map.of(SkillParameter.SECONDS, 5f, SkillParameter.POWER, 1.5f)), skill.level(1));
        assertEquals(skill, again(ArmourData.SKILL, skill));
        for (var wrong : List.of("{}", "{'family': 'weapon', 'levels': []}", "{'levels': [{}]}", "{'family': 'weapon', 'levels': [{'luck': 1}]}",
                "{'family': 'weapon', 'levels': [{'affinity': 101}]}", "{'family': 'armour', 'levels': [{'fixed_cost': -1}]}",
                "{'family': 'weapon', 'levels': [{'always': {'raw': 1}}]}",
                "{'family': 'weapon', 'levels': [{'full_health': 3}]}", "{'family': 'weapon', 'levels': [{'full_health': {'chain': {}}}]}",
                "{'family': 'weapon', 'levels': [{'chain': {'raw': 1}}]}", "{'family': 'weapon', 'levels': [{'full_health': {'raw': 1, 'seconds': 2}}]}",
                "{'family': 'weapon', 'levels': [{'seconds': 2}]}")) {
            assertTrue(read(ArmourData.SKILL, wrong).isError(), wrong);
        }
        // Both are keys of a level.
        for (var condition : Condition.all()) {
            for (var parameter : SkillParameter.all()) {
                assertNotEquals(condition.id, parameter.id);
            }
        }
        var error = read(ArmourData.SKILL, "{'family': 'weapon', 'levels': [{'raw': 1}, {'red_health': {'affinity': 101}}]}").error().orElseThrow().message();
        assertTrue(error.contains("red_health") && error.contains("affinity must be from -100"), error);
    }

    /** The namespace says whose it is: a name without one is ours, as in the files written before. */
    @Test
    void skillsWithWhatAnotherModAdds() {
        String json = "{'family': 'armour', 'levels': [{'raw': 1, 'data_test:sparks': 3, 'data_test:struck': {'seconds': 5, 'data_test:sparks': 9}}]}";
        assertTrue(read(ArmourData.SKILL, json).error().orElseThrow().message().contains("Unknown name \"data_test:sparks\""), "not added yet");
        var sparks = SkillParameter.sum("data_test:sparks", 0, 10);
        var struck = Condition.timed("data_test:struck");
        var skill = read(ArmourData.SKILL, json).getOrThrow();
        assertEquals(Map.of(Condition.ALWAYS, Map.of(SkillParameter.RAW, 1f, sparks, 3f), struck, Map.of(SkillParameter.SECONDS, 5f, sparks, 9f)), skill.level(1));
        assertEquals(skill, again(ArmourData.SKILL, skill));
        for (var wrong : List.of("{'sparks': 1}", "{'data_test:sparks': 11}", "{'data_test:struck': {'data_test:sparks': 1}}", "{'other:sparks': 1}")) {
            assertTrue(read(ArmourData.SKILL, "{'family': 'armour', 'levels': [" + wrong + "]}").isError(), wrong);
        }
    }

    @Test
    void jewelsAndReinforcements() {
        var jewel = read(ArmourData.JEWEL, "{'kind': 'weapon', 'tier': 1, 'skills': {'a:b': 1}}").getOrThrow();
        assertEquals(new Jewel(SkillFamily.WEAPON, 1, Map.of("a:b", 1)), jewel);
        assertTrue(read(ArmourData.JEWEL, "{'kind': 'weapon', 'tier': 0, 'skills': {}}").isError());
        assertEquals(new Reinforcement(1, List.of(10, 30, 60)),
                read(ArmourData.REINFORCEMENT, "{'defence': 1, 'points': [10, 30, 60]}").getOrThrow());
        for (var wrong : List.of("[]", "[0]", "[10, 10]", "[10, 5]")) {
            assertTrue(read(ArmourData.REINFORCEMENT, "{'defence': 1, 'points': " + wrong + "}").isError(), wrong);
        }
    }

    private static <T> T again(Codec<T> codec, T value) {
        return codec.parse(JsonOps.INSTANCE, codec.encodeStart(JsonOps.INSTANCE, value).getOrThrow()).getOrThrow();
    }

    /** The numbers that players read in the guide. */
    @Test
    void ourFilesAreRight() throws Exception {
        var attack = file(ArmourData.SKILL, "skill/attack");
        assertEquals(new Skill(SkillFamily.WEAPON, Stream.of(Map.of(SkillParameter.RAW, 3f), Map.of(SkillParameter.RAW, 5f), Map.of(SkillParameter.RAW, 7f),
                Map.of(SkillParameter.RAW_FACTOR, 1.02f, SkillParameter.RAW, 8f), Map.of(SkillParameter.RAW_FACTOR, 1.04f, SkillParameter.RAW, 9f))
                .map(level -> Map.of(Condition.ALWAYS, level)).toList()), attack);
        assertLevels("keen_eye", SkillFamily.WEAPON, SkillParameter.AFFINITY, 4, 8, 12, 16, 20);
        assertLevels("lasting_edge", SkillFamily.WEAPON, SkillParameter.EDGE_KEPT, 10, 25, 50);
        assertLevels("constitution", SkillFamily.ARMOUR, SkillParameter.FIXED_COST, 0.9f, 0.8f, 0.7f, 0.6f, 0.5f);
        assertLevels("stamina_regeneration", SkillFamily.ARMOUR, SkillParameter.STAMINA_REFILL, 1.1f, 1.3f, 1.5f);
        assertEquals(List.of(), file(ArmourData.SET, "armour_set/wayfarer").tiers(), "no bonus for now");
    }

    private static void assertLevels(String name, SkillFamily family, SkillParameter parameter, float... values) throws Exception {
        var skill = file(ArmourData.SKILL, "skill/" + name);
        assertEquals(family, skill.family(), name);
        assertEquals(values.length, skill.maxLevel(), name);
        for (int i = 0; i < values.length; i++) {
            assertEquals(Map.of(Condition.ALWAYS, Map.of(parameter, values[i])), skill.level(i + 1), name);
        }
    }

    private static <T> T file(Codec<T> codec, String name) throws Exception {
        try (var stream = ArmourDataTest.class.getResourceAsStream("/data/wyverncraft/wyverncraft/" + name + ".json")) {
            return codec.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))).getOrThrow();
        }
    }
}
