package dev.wyverncraft.armour.rules;

import dev.wyverncraft.armour.rules.Worn.Source;
import dev.wyverncraft.damage.rules.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static dev.wyverncraft.armour.rules.SkillFamily.ARMOUR;
import static dev.wyverncraft.armour.rules.SkillFamily.WEAPON;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** With made-up skills, sets and groups: no shipped set has a bonus yet. */
class WornTest {
    private static final Map<String, Skill> SKILLS = Map.of(
            "attack", skill(WEAPON, Map.of(SkillParameter.RAW, 3f), Map.of(SkillParameter.RAW, 5f), Map.of(SkillParameter.RAW, 7f),
                    Map.of(SkillParameter.RAW_FACTOR, 1.02f, SkillParameter.RAW, 8f), Map.of(SkillParameter.RAW_FACTOR, 1.04f, SkillParameter.RAW, 9f)),
            "breath", skill(ARMOUR, Map.of(SkillParameter.FIXED_COST, 0.9f), Map.of(SkillParameter.FIXED_COST, 0.8f),
                    Map.of(SkillParameter.FIXED_COST, 0.7f), Map.of(SkillParameter.FIXED_COST, 0.6f), Map.of(SkillParameter.FIXED_COST, 0.5f)),
            "lightness", skill(ARMOUR, Map.of(SkillParameter.FIXED_COST, 0.5f)),
            "calm", new Skill(ARMOUR, Collections.nCopies(3, Map.of())),
            "edge", skill(WEAPON, Map.of(SkillParameter.EDGE_KEPT, 25f)),
            "wounded", new Skill(ARMOUR, List.of(Map.of(Condition.LOW_HEALTH, Map.of(SkillParameter.RAW, 4f),
                    Condition.ALWAYS, Map.of(SkillParameter.RAW, 1f)))),
            "rested", new Skill(ARMOUR, List.of(Map.of(Condition.RESTED, Map.of(SkillParameter.RAW, 10f), Condition.RIPOSTE,
                    Map.of(SkillParameter.RAW_FACTOR, 1.5f, SkillParameter.SECONDS, 2.5f)))));
    private static final ArmourSet.Tier TWO = new ArmourSet.Tier(2, Map.of("calm", 1)), FOUR = new ArmourSet.Tier(4, Map.of("calm", 2));
    private static final Map<String, ArmourSet> SETS = Map.of("replacing", new ArmourSet(List.of(FOUR, TWO), true),
            "adding", new ArmourSet(List.of(new ArmourSet.Tier(4, Map.of("calm", 1, "attack", 1)), TWO), false));
    private static final Map<String, ArmourGroup> GROUPS = Map.of("crest", new ArmourGroup(3, Map.of("breath", 1)));

    @SafeVarargs
    private static Skill skill(SkillFamily family, Map<SkillParameter, Float>... levels) {
        return new Skill(family, Arrays.stream(levels).map(level -> Map.of(Condition.ALWAYS, level)).toList());
    }

    private static final Worn.Catalogue KNOWN = new Worn.Catalogue() {
        @Override
        public Skill skill(String id) {
            return SKILLS.get(id);
        }

        @Override
        public ArmourSet set(String id) {
            return SETS.get(id);
        }

        @Override
        public ArmourGroup group(String id) {
            return GROUPS.get(id);
        }
    };

    private static Worn worn(Source... sources) {
        return Worn.of(List.of(sources), KNOWN);
    }

    private static Source source(Carrier carrier, Map<String, Integer> skills, Jewel... jewels) {
        return new Source(carrier, new ArmourPiece(0, Map.of(), skills, Optional.empty()), List.of(jewels));
    }

    private static Source armour(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills) {
        return new Source(Carrier.ARMOUR, new ArmourPiece(defence, resistances, skills, Optional.empty()), List.of());
    }

    private static Source piece(String set, String... groups) {
        return new Source(Carrier.ARMOUR, new ArmourPiece(1, Map.of(), Map.of(), Optional.ofNullable(set), List.of(groups), List.of()), List.of());
    }

    @Test
    void nothingWorn() {
        assertEquals(Worn.NOTHING, worn());
        assertEquals(0, Worn.NOTHING.level("attack"));
        assertEquals(0, Worn.NOTHING.resistance(Element.FIRE));
        assertEquals(25, Worn.NOTHING.cost(25));
        assertFalse(Worn.NOTHING.happens(SkillParameter.EDGE_KEPT, Set.of(), 0));
        assertEquals(1, Worn.NOTHING.value(SkillParameter.RAW_FACTOR));
    }

    @Test
    void piecesAddUp() {
        var worn = worn(armour(7, Map.of(Element.FIRE, -5, Element.ICE, 3), Map.of("breath", 2)),
                armour(10, Map.of(Element.FIRE, 2), Map.of("breath", 1, "calm", 1)));
        assertEquals(17, worn.defence());
        assertEquals(-3, worn.resistance(Element.FIRE));
        assertEquals(3, worn.resistance(Element.ICE));
        assertEquals(0, worn.resistance(Element.VOID));
        assertEquals(Map.of("breath", 3, "calm", 1), worn.skills());
    }

    @Test
    void aWeaponProtectsFromNothingAndHelpsNoSet() {
        var piece = new ArmourPiece(50, Map.of(Element.FIRE, 50), Map.of(), Optional.of("replacing"), List.of("crest"), List.of());
        var worn = worn(new Source(Carrier.WEAPON, piece, List.of()), new Source(Carrier.TALISMAN, piece, List.of()));
        assertEquals(50, worn.defence(), "only the talisman");
        assertEquals(50, worn.resistance(Element.FIRE));
        assertEquals(Map.of(), worn.sets());
        assertEquals(Map.of(), worn.groups());
    }

    @Test
    void levelsStopAtTheHighest() {
        assertEquals(5, worn(source(Carrier.WEAPON, Map.of("attack", 7))).level("attack"), "a weapon of an old data pack");
        // Armour 2, its jewel 2, the talisman 2.
        assertEquals(5, worn(source(Carrier.ARMOUR, Map.of("breath", 2), new Jewel(ARMOUR, 1, Map.of("breath", 2))),
                source(Carrier.TALISMAN, Map.of("breath", 2))).level("breath"));
    }

    @Test
    void aSkillThatDoesNotExistIsIgnored() {
        assertEquals(Map.of(), worn(source(Carrier.TALISMAN, Map.of("unknown", 2))).skills());
    }

    @ParameterizedTest
    @CsvSource({"WEAPON, 1, 0", "ARMOUR, 0, 1", "TALISMAN, 1, 1"})
    void aSkillWorksFromItsOwnFamily(Carrier carrier, int attack, int breath) {
        var skills = Map.of("attack", 1, "breath", 1);
        for (var source : List.of(source(carrier, skills), source(carrier, Map.of(), new Jewel(WEAPON, 1, skills), new Jewel(ARMOUR, 1, skills)))) {
            assertEquals(attack, worn(source).level("attack"));
            assertEquals(breath, worn(source).level("breath"));
        }
    }

    @ParameterizedTest
    @CsvSource({"1, 0, 0", "2, 1, 1", "3, 1, 1", "4, 2, 2", "5, 2, 2"})
    void setBonusesComeWithEnoughPieces(int pieces, int replacing, int adding) {
        // Four pieces give 2 either way: the second tier once, or both bonuses together.
        var worn = Worn.of(Collections.nCopies(pieces, piece("replacing")), KNOWN);
        assertEquals(pieces, worn.pieces("replacing"));
        assertEquals(replacing, worn.level("calm"));
        worn = Worn.of(Collections.nCopies(pieces, piece("adding")), KNOWN);
        assertEquals(adding, worn.level("calm"));
        assertEquals(0, worn.level("attack"), "of the family of the weapons");
    }

    @Test
    void aGroupGoesAcrossTheSets() {
        var worn = worn(piece("replacing", "crest", "crest"), piece("replacing", "crest"));
        assertEquals(2, worn.groups().get("crest"), "a piece counts once");
        assertEquals(Map.of("calm", 1), worn.skills());
        worn = worn(piece("replacing", "crest"), piece("replacing", "crest"), piece("other", "crest"));
        assertEquals(Map.of("calm", 1, "breath", 1), worn.skills());
        var all = new ArrayList<>(Collections.nCopies(4, piece("replacing", "crest")));
        all.add(piece("other", "crest"));
        assertEquals(Map.of("calm", 2, "breath", 1), Worn.of(all, KNOWN).skills());
    }

    @Test
    void valuesOfTheLevelReached() {
        var worn = worn(source(Carrier.WEAPON, Map.of("attack", 5, "edge", 1)));
        assertEquals(1.04f, worn.value(SkillParameter.RAW_FACTOR));
        assertEquals(9, worn.value(SkillParameter.RAW));
        assertTrue(worn.happens(SkillParameter.EDGE_KEPT, Set.of(), 0.2499f));
        assertFalse(worn.happens(SkillParameter.EDGE_KEPT, Set.of(), 0.25f));
    }

    @Test
    void anActionNeverCostsLessThanHalf() {
        float[] costs = {22.5f, 20, 17.5f, 15, 12.5f};
        for (int level = 1; level <= 5; level++) {
            assertEquals(costs[level - 1], worn(source(Carrier.ARMOUR, Map.of("breath", level))).cost(25), 1e-5);
        }
        assertEquals(12.5f, worn(source(Carrier.ARMOUR, Map.of("breath", 5, "lightness", 1))).cost(25));
    }

    /** Everything meets in one place, with or without the condition of each part. */
    @Test
    void conditionsAddTheirPart() {
        var worn = worn(source(Carrier.TALISMAN, Map.of("wounded", 1, "rested", 1, "attack", 4)));
        assertEquals(9, worn.value(SkillParameter.RAW));
        assertEquals(13, worn.value(SkillParameter.RAW, Set.of(Condition.LOW_HEALTH)));
        assertEquals(23, worn.value(SkillParameter.RAW, Set.of(Condition.LOW_HEALTH, Condition.RESTED, Condition.CHAIN)));
        assertEquals(1.02f * 1.5f, worn.value(SkillParameter.RAW_FACTOR, Set.of(Condition.RIPOSTE)), 1e-6);
        assertTrue(worn.awaits(Condition.RESTED));
        assertFalse(worn.awaits(Condition.CHAIN));
        assertEquals(50, worn.ticks(Condition.RIPOSTE));
        assertEquals(0, worn.ticks(Condition.COUNTER));
    }
}
