package dev.wyverncraft;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wyverncraft.beast.rules.GalevoltCharge;
import dev.wyverncraft.combat.rules.GreatswordMoves;
import dev.wyverncraft.combat.rules.HammerMoves;
import dev.wyverncraft.damage.Names;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.beast.BeastPart;
import dev.wyverncraft.beast.BloodClawBody;
import dev.wyverncraft.beast.CorvalithBody;
import dev.wyverncraft.beast.GalevoltBody;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.equipment.Place;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssetsTest {
    private static final String ROOT = "/assets/wyverncraft/";

    @ParameterizedTest
    @ValueSource(strings = {
            "hunters_greatsword", "hunters_hammer", "hunters_hammer_power", "ember_hammer", "ember_hammer_power", "tide_hammer", "tide_hammer_power", "storm_hammer", "storm_hammer_power", "frost_hammer", "frost_hammer_power", "void_hammer", "void_hammer_power",
            "keen_hammer", "keen_hammer_power", "bloodclaw_hammer", "bloodclaw_hammer_power", "galevolt_hammer", "galevolt_hammer_power",
            "bloodclaw_greatsword", "galevolt_greatsword", "ember_greatsword", "keen_greatsword", "tide_greatsword", "storm_greatsword", "frost_greatsword",
            "void_greatsword", "whetstone", "hunting_ration", "hunting_potion", "camp_meal", "hearty_meal", "fish_soup", "training_dummy", "sparring_dummy", "beast_baton", "admin_sword", "corvalith_spawn_egg",
            "wayfarer_helmet", "wayfarer_chestplate", "wayfarer_gloves", "wayfarer_belt", "wayfarer_leggings", "wayfarer_boots",
            "hunters_talisman", "hunters_talisman_ii", "bestiary", "binoculars",
            "corvalith_feather", "corvalith_talon", "corvalith_crest_shard", "corvalith_tail_crystal",
            "bloodclaw_spawn_egg", "bloodclaw_hide", "bloodclaw_claw", "bloodclaw_fang", "bloodclaw_tail_spur",
            "galevolt_spawn_egg", "galevolt_plate", "galevolt_horn", "galevolt_talon", "galevolt_fulgurite"
    })
    void itemModelsOnlyUseFilesThatExist(String name) throws IOException {
        JsonObject model = json("models/item/" + name + ".json");
        if (model.has("textures")) {
            model.getAsJsonObject("textures").asMap().values().forEach(texture -> requireOurs(texture.getAsString(), "textures/", ".png"));
        }
    }

    @Test
    void everyMoveOfTheHammerHasItsAnimation() {
        requireOurs("wyverncraft:hammer_charge", "player_animations/", ".json");
        requireOurs("wyverncraft:hammer_slide", "player_animations/", ".json");
        HammerMoves.MOVES.attacks().forEach(attack -> requireOurs("wyverncraft:hammer_" + attack, "player_animations/", ".json"));
    }

    private static List<String> files(String folder) throws Exception {
        try (var files = Files.list(Path.of(AssetsTest.class.getResource(folder).toURI()))) {
            return files.map(file -> file.getFileName().toString().replace(".json", "")).sorted().toList();
        }
    }

    /** What the panel and the marks show, and what the tooltips say. */
    @Test
    void eachSkillHasItsPictureAndItsWords() throws Exception {
        JsonObject words = json("lang/en_us.json");
        var skills = files("/data/wyverncraft/wyverncraft/skill");
        assertEquals(52, skills.size());
        for (String skill : skills) {
            requireOurs("wyverncraft:gui/skill/" + skill, "textures/", ".png");
            assertTrue(words.has("skill.wyverncraft." + skill), skill);
        }
        for (var parameter : SkillParameter.all()) if (!parameter.id.contains(":")) {
            assertTrue(words.has(parameter.textKey("skill_effect")), parameter.id);
        }
        for (var condition : Condition.all()) if (!condition.id.contains(":")) {
            assertTrue(condition == Condition.ALWAYS || words.has(condition.textKey("condition")), condition.id);
        }
    }

    @Test
    void whatTheForgeMakesHasItsPicture() throws Exception {
        JsonObject words = json("lang/en_us.json");
        for (String recipe : files("/data/wyverncraft/recipe/forge")) {
            if (recipe.contains("_jewel") || recipe.contains("_talisman")) {
                itemModelsOnlyUseFilesThatExist(recipe);
                assertTrue(words.has("item.wyverncraft." + recipe), recipe);
            }
        }
    }

    /** Named by the slot, which would show the purple squares of a missing texture without it. */
    @ParameterizedTest
    @EnumSource(Place.class)
    void emptySlotsHaveTheirOutline(Place place) {
        requireOurs(place.outline.toString(), "textures/", ".png");
    }

    @ParameterizedTest
    @ValueSource(strings = {"wayfarer", "edge_surveyor", "flood_warden", "ember_tiler", "spore_watcher", "corvalith", "bloodclaw", "galevolt"})
    void everySetHasItsLookAndItsName(String set) throws IOException {
        requireOurs("wyverncraft:entity/armour/" + set, "textures/", ".png");
        assertTrue(json("lang/en_us.json").has("armour_set.wyverncraft." + set));
        for (String piece : List.of("helmet", "chestplate", "belt", "leggings", "boots")) {
            itemModelsOnlyUseFilesThatExist(set + "_" + piece);
            assertTrue(json("lang/en_us.json").has("item.wyverncraft." + set + "_" + piece), piece);
        }
        // Wrong names would leave a part of the body bare without a word.
        var bones = new ArrayList<String>();
        json("geometry/" + (set.equals("wayfarer") ? "armour" : "armour/" + set) + ".json").getAsJsonArray("bones")
                .forEach(bone -> bones.add(bone.getAsJsonObject().get("name").getAsString()));
        assertTrue(bones.containsAll(List.of("helmet_head", "chest_body", "chest_right_arm", "chest_left_arm", "belt_body",
                "leggings_right_leg", "leggings_left_leg", "boots_right_leg", "boots_left_leg")), bones.toString());
    }

    @ParameterizedTest
    @ValueSource(strings = {"stone", "iron", "embers"})
    void theForgeHasItsTextures(String name) throws IOException {
        String texture = json("models/block/forge.json").getAsJsonObject("textures").get(name).getAsString();
        requireOurs(texture, "textures/", ".png");
    }

    @ParameterizedTest
    @ValueSource(strings = {"smith", "merchant", "cook", "angler", "champion"})
    void theHubKnowsEachRole(String name) throws IOException {
        requireOurs("wyverncraft:entity/townsfolk/" + name, "textures/", ".png");
        itemModelsOnlyUseFilesThatExist(name + "_spawn_egg");
        assertTrue(json("lang/en_us.json").has("role.wyverncraft." + name));
    }

    /** A missing step would leave the arms where they were, without a word. */
    @Test
    void armWrestlingHasAnAnimationForEachStepOfTheBalance() {
        for (int step = 0; step <= 12; step++) {
            requireOurs("wyverncraft:arm_wrestling_" + step, "player_animations/", ".json");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"arm_wrestling_barrel", "stool", "bench", "bench_seat", "bench_low", "bench_high", "fulgurite_1", "fulgurite_2", "fulgurite_3"})
    void theBlocksHaveTheirTextures(String name) throws IOException {
        json("models/block/" + name + ".json").getAsJsonObject("textures").asMap().values()
                .forEach(texture -> requireOurs(texture.getAsString(), "textures/", ".png"));
    }

    @Test
    void frenchAndEnglishNameTheSameThings() throws IOException {
        JsonObject english = json("lang/en_us.json");
        assertTrue(english.has("item.wyverncraft.hunters_greatsword"));
        assertEquals(english.keySet(), json("lang/fr_fr.json").keySet());
    }

    /** For the help in the corner of the screen. */
    @Test
    void everyMoveOfAWeaponHasItsName() throws IOException {
        JsonObject words = json("lang/en_us.json");
        for (var family : Map.of("greatsword", GreatswordMoves.MOVES, "hammer", HammerMoves.MOVES).entrySet()) {
            var names = new HashSet<>(family.getValue().attacks());
            names.addAll(family.getValue().charges());
            if (family.getValue().power() != null) {
                names.add("power");
            }
            for (String name : names) {
                String key = "move.wyverncraft." + family.getKey() + "." + name;
                assertTrue(words.has(key), key);
            }
        }
    }

    /** On the menu of the baton. */
    @Test
    void everyMoveOfABeastHasItsName() throws IOException {
        JsonObject words = json("lang/en_us.json");
        for (var species : Map.of("corvalith", CorvalithBody.SPECIES, "bloodclaw", BloodClawBody.SPECIES, "galevolt", GalevoltBody.SPECIES).entrySet()) {
            for (var move : species.getValue().moves()) {
                String key = "beast_move.wyverncraft." + species.getKey() + "." + move.toString().toLowerCase(Locale.ROOT);
                assertTrue(words.has(key), key);
            }
        }
    }

    /** Without one the bestiary would not show the attack: at least the strongest of each beast need it. */
    @Test
    void theBestiaryTellsHowToAvoidTheWorstAttacks() throws IOException {
        JsonObject words = json("lang/en_us.json");
        for (var species : Map.of("corvalith", CorvalithBody.SPECIES, "bloodclaw", BloodClawBody.SPECIES, "galevolt", GalevoltBody.SPECIES).entrySet()) {
            String prefix = "beast_move.wyverncraft." + species.getKey() + ".";
            for (var move : species.getValue().moves()) {
                String name = move.toString().toLowerCase(Locale.ROOT), both = name.replaceFirst("^(left|right)_", "");
                double damage = move.strikes().stream().mapToDouble(BeastMove::damage).sum();
                if (damage >= 50) {
                    assertTrue(words.has(prefix + both + ".advice"), prefix + both);
                }
            }
        }
    }

    @Test
    void everyConditionOfABeastHasItsName() throws IOException {
        JsonObject words = json("lang/en_us.json");
        for (String name : List.of("whole", "dying", "fury", "tired", "calm", "enraged", "charged")) {
            assertTrue(words.has("beast_condition.wyverncraft." + name), name);
        }
        for (var level : GalevoltCharge.Level.values()) {
            assertTrue(words.has("baton.wyverncraft.charge_" + Names.of(level)), level.name());
        }
    }

    @Test
    void everyPartOfABeastHasItsName() throws IOException {
        for (var species : List.of(CorvalithBody.SPECIES, BloodClawBody.SPECIES, GalevoltBody.SPECIES)) {
            for (BeastPart part : species.parts()) {
                assertTrue(json("lang/en_us.json").has("beast_part.wyverncraft." + part.name()));
            }
        }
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
