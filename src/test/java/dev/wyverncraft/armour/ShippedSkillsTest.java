package dev.wyverncraft.armour;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import dev.wyverncraft.armour.rules.ArmourGroup;
import dev.wyverncraft.armour.rules.ArmourPiece;
import dev.wyverncraft.armour.rules.ArmourSet;
import dev.wyverncraft.armour.rules.Carrier;
import dev.wyverncraft.armour.rules.Condition;
import dev.wyverncraft.armour.rules.Protection;
import dev.wyverncraft.armour.rules.Skill;
import dev.wyverncraft.armour.rules.SkillParameter;
import dev.wyverncraft.armour.rules.Worn;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.Critical;
import dev.wyverncraft.damage.rules.Damage;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import dev.wyverncraft.damage.rules.PhysicalType;
import dev.wyverncraft.damage.rules.Sharpness;
import dev.wyverncraft.damage.rules.WeaponStats;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The skills of our own files, as a hunter with a talisman of that level has them: what they change, when, and what they leave alone. */
class ShippedSkillsTest {
    private static final Worn.Catalogue SHIPPED = new Worn.Catalogue() {
        private final Map<String, Skill> read = new HashMap<>();

        @Override
        public Skill skill(String id) {
            return read.computeIfAbsent(id, name -> {
                try (var stream = ShippedSkillsTest.class.getResourceAsStream("/data/wyverncraft/wyverncraft/skill/" + name + ".json")) {
                    return ArmourData.SKILL.parse(JsonOps.INSTANCE, JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8))).getOrThrow();
                } catch (IOException error) {
                    throw new UncheckedIOException(error);
                }
            });
        }

        @Override
        public ArmourSet set(String id) {
            return null;
        }

        @Override
        public ArmourGroup group(String id) {
            return null;
        }
    };
    private static final WeaponStats PLAIN = new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), 0);
    private static final WeaponStats FIERY = new WeaponStats(100, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 300)), 0);

    private static Worn worn(int defence, Map<String, Integer> skills) {
        return Worn.of(List.of(new Worn.Source(Carrier.TALISMAN, new ArmourPiece(defence, Map.of(), skills, Optional.empty()), List.of())), SHIPPED);
    }

    private static Worn worn(String skill, int level) {
        return worn(0, Map.of(skill, level));
    }

    /** At its first level and at its last one. Nothing without the condition, whatever else is true. */
    @ParameterizedTest
    @CsvSource({
            "masters_blow, 1, always, critical, 0.03",
            "masters_blow, 5, always, critical, 0.15",
            "swift_draw, 1, draw_attack, affinity, 50",
            "swift_draw, 3, draw_attack, affinity, 100",
            "riposte, 1, riposte, seconds, 12",
            "riposte, 1, riposte, power, 1.05",
            "riposte, 3, riposte, seconds, 12",
            "riposte, 3, riposte, power, 1.15",
            "fire_attack, 1, fire, element, 40",
            "fire_attack, 3, fire, element_factor, 1.2",
            "fire_attack, 3, fire, element, 60",
            "water_attack, 1, water, element, 40",
            "water_attack, 3, water, element_factor, 1.2",
            "water_attack, 3, water, element, 60",
            "thunder_attack, 1, thunder, element, 40",
            "thunder_attack, 3, thunder, element_factor, 1.2",
            "thunder_attack, 3, thunder, element, 60",
            "ice_attack, 1, ice, element, 40",
            "ice_attack, 3, ice, element_factor, 1.2",
            "ice_attack, 3, ice, element, 60",
            "void_attack, 1, void, element, 40",
            "void_attack, 3, void, element_factor, 1.2",
            "void_attack, 3, void, element, 60",
            "elemental_critical, 1, always, critical_element, 0.07",
            "elemental_critical, 3, always, critical_element, 0.21",
            "concentration, 1, always, charge_time, 0.95",
            "concentration, 3, always, charge_time, 0.85",
            "longer_edge, 1, always, edge_points, 10",
            "longer_edge, 5, always, edge_points, 50",
            "quick_sharpening, 1, always, sharpening_saved, 20",
            "quick_sharpening, 2, always, sharpening_saved, 40",
            "lasting_polish, 1, polished, seconds, 30",
            "lasting_polish, 1, polished, edge_kept, 100",
            "lasting_polish, 3, polished, seconds, 90",
            "lasting_polish, 3, polished, edge_kept, 100",
            "stubborn_blade, 1, hard_zone, power, 1.1",
            "stubborn_blade, 3, hard_zone, power, 1.3",
            "guard, 1, always, guard, 10",
            "guard, 1, always, guard_cost, 0.85",
            "guard, 3, always, guard, 30",
            "guard, 3, always, guard_cost, 0.5",
            "heavy_guard, 1, always, guard_through, 0.9",
            "heavy_guard, 1, always, guard_up, 0.3",
            "heavy_guard, 3, always, guard_through, 0.7",
            "heavy_guard, 3, always, guard_up, 0.8",
            "weak_point, 1, weak_zone, affinity, 5",
            "weak_point, 5, weak_zone, affinity, 30",
            "full_health, 1, full_health, raw, 3",
            "full_health, 5, full_health, raw, 20",
            "last_breath, 1, low_health, defence, 20",
            "last_breath, 5, low_health, power, 1.3",
            "last_breath, 5, low_health, defence_kept, 0",
            "quiet_strength, 1, rested, affinity, 10",
            "quiet_strength, 3, rested, affinity, 30",
            "chain, 1, chain, seconds, 5",
            "chain, 1, chain, raw, 5",
            "chain, 1, chain, element, 50",
            "chain, 1, long_chain, seconds, 5",
            "chain, 1, long_chain, raw, 10",
            "chain, 1, long_chain, element, 80",
            "chain, 5, chain, seconds, 5",
            "chain, 5, chain, raw, 5",
            "chain, 5, chain, element, 50",
            "chain, 5, long_chain, seconds, 5",
            "chain, 5, long_chain, raw, 18",
            "chain, 5, long_chain, element, 200",
            "grudge, 1, red_health, raw, 5",
            "grudge, 5, red_health, raw, 25",
            "payback, 1, counter, seconds, 30",
            "payback, 1, counter, raw, 10",
            "payback, 3, counter, seconds, 45",
            "payback, 3, counter, raw, 25",
            "part_breaker, 1, always, breaking, 1.1",
            "part_breaker, 3, always, breaking, 1.3",
            "quick_sheathe, 1, always, sheathe_speed, 1.1",
            "quick_sheathe, 3, always, sheathe_speed, 1.4",
            "defence, 1, always, defence, 2",
            "defence, 7, always, defence_factor, 1.1",
            "defence, 7, always, defence, 14",
            "defence, 7, always, resistance, 5",
            "fire_resistance, 1, always, fire_resistance, 6",
            "fire_resistance, 3, always, fire_resistance, 20",
            "fire_resistance, 3, always, defence, 4",
            "water_resistance, 1, always, water_resistance, 6",
            "water_resistance, 3, always, water_resistance, 20",
            "water_resistance, 3, always, defence, 4",
            "thunder_resistance, 1, always, thunder_resistance, 6",
            "thunder_resistance, 3, always, thunder_resistance, 20",
            "thunder_resistance, 3, always, defence, 4",
            "ice_resistance, 1, always, ice_resistance, 6",
            "ice_resistance, 3, always, ice_resistance, 20",
            "ice_resistance, 3, always, defence, 4",
            "void_resistance, 1, always, void_resistance, 6",
            "void_resistance, 3, always, void_resistance, 20",
            "void_resistance, 3, always, defence, 4",
            "lucky_star, 1, always, softening, 25",
            "lucky_star, 1, always, softened, 0.85",
            "lucky_star, 3, always, softening, 25",
            "lucky_star, 3, always, softened, 0.5",
            "recovery, 1, always, healing, 1.1",
            "recovery, 3, always, healing, 1.3",
            "red_recovery, 1, always, red_healing, 2",
            "red_recovery, 3, always, red_healing, 4",
            "poison_resistance, 1, always, poison_time, 0.7",
            "poison_resistance, 3, always, poison_time, 0",
            "firm_footing, 1, always, push, 0.5",
            "firm_footing, 3, always, push, 0",
            "longer_roll, 1, always, roll_distance, 1.1",
            "longer_roll, 3, always, roll_distance, 1.4",
            "evasion, 1, always, roll_safe, 1",
            "evasion, 5, always, roll_safe, 5",
            "hunger_resistance, 1, always, hunt_wear, 0.6667",
            "hunger_resistance, 3, always, hunt_wear, 0",
            "hearty_appetite, 1, always, eating_time, 0.83",
            "hearty_appetite, 3, always, eating_time, 0.57",
            "leftovers, 1, always, leftovers, 10",
            "leftovers, 3, always, leftovers, 45",
            "long_potion, 1, always, effect_time, 1.1",
            "long_potion, 3, always, effect_time, 1.5",
            "steel_shoulder, 1, always, shoulder_through, 0.8",
            "steel_shoulder, 3, always, shoulder_through, 0.4",
            "quick_rise, 1, always, rise_saved, 6",
            "quick_rise, 3, always, rise_saved, 18",
            "slipstream, 1, dodge, stamina_back, 10",
            "slipstream, 1, dodge, recharge, 5",
            "slipstream, 1, dodge, affinity, 0",
            "slipstream, 2, dodge, stamina_back, 10",
            "slipstream, 2, dodge, recharge, 5",
            "slipstream, 2, dodge, affinity, 15",
            "slipstream, 2, dodge, seconds, 8",
            "scarlet_fury, 1, red_health, affinity, 10",
            "scarlet_fury, 1, red_health, raw, 0",
            "scarlet_fury, 2, red_health, affinity, 20",
            "scarlet_fury, 2, red_health, raw, 8",
            "overvoltage, 1, chain, element, 20",
            "overvoltage, 1, chain, affinity, 0",
            "overvoltage, 1, long_chain, affinity, 10",
            "overvoltage, 1, long_chain, element, 40",
            "overvoltage, 1, long_chain, raw, 0",
            "overvoltage, 2, long_chain, affinity, 15",
            "overvoltage, 2, long_chain, element, 80",
            "overvoltage, 2, long_chain, raw, 6"
    })
    void eachSkillChangesThisWhenItsConditionIsMet(String skill, int level, String condition, String parameter, float value) {
        var when = Condition.of(condition);
        var what = SkillParameter.of(parameter);
        var worn = worn(skill, level);
        assertEquals(value, worn.value(what, Set.of(when)), 1e-6);
        if (when != Condition.ALWAYS) {
            var others = new HashSet<>(Condition.all());
            others.remove(when);
            // The two parts of a chain are two conditions of the same skill.
            others.removeAll(Set.of("chain", "overvoltage").contains(skill) ? Set.of(Condition.CHAIN, Condition.LONG_CHAIN) : Set.of());
            assertEquals(what.neutral(), worn.value(what, others));
        }
        assertEquals(level, worn(skill, level == 1 ? 1 : 100).level(skill), "the highest level");
    }

    private static float total(WeaponStats weapon, Worn worn, float motion, float zone, Critical critical, Condition... active) {
        var now = Set.of(active);
        return Damage.of(worn.strengthen(weapon, now), Sharpness.WHITE, new Blow(PhysicalType.SEVERING, motion, 1),
                new HitZones(Map.of(PhysicalType.SEVERING, zone), Map.of(Element.FIRE, 20f)), critical, worn.value(SkillParameter.CRITICAL, now),
                worn.value(SkillParameter.CRITICAL_ELEMENT, now)).total();
    }

    @ParameterizedTest
    @CsvSource({"100, true, weak_zone", "45, true, weak_zone", "45, false, weak_zone", "44, true, always", "40, true, always", "39.9, true, hard_zone",
            "39.9, false, always", "0, true, hard_zone"})
    void whatThePartMakesTrue(float zone, boolean blade, String expected) {
        assertEquals(Condition.of(expected), Condition.of(zone, blade));
    }

    @Test
    void attackAtItsHighestMakes113Of100() {
        assertEquals(113, worn("attack", 5).strengthen(PLAIN, Set.of()).raw(), 1e-4);
    }

    /** The points come after the factor of attack, and the states multiply the whole. */
    @Test
    void theOrderOfTheRawStrength() {
        var worn = worn(0, Map.of("attack", 5, "full_health", 5, "riposte", 3));
        assertEquals((104 + 9 + 20) * 1.15f, worn.strengthen(PLAIN, Set.of(Condition.FULL_HEALTH, Condition.RIPOSTE)).raw(), 1e-3);
        assertEquals(113 * 1.15f, worn.strengthen(PLAIN, Set.of(Condition.RIPOSTE)).raw(), 1e-3);
    }

    @Test
    void affinityStaysWithinItsBounds() {
        var worn = worn(0, Map.of("weak_point", 5, "quiet_strength", 3, "swift_draw", 3, "keen_eye", 5));
        assertEquals(50, worn.strengthen(PLAIN, Set.of(Condition.WEAK_ZONE)).affinity());
        assertEquals(100, worn.strengthen(PLAIN, Set.of(Condition.WEAK_ZONE, Condition.RESTED, Condition.DRAW_ATTACK)).affinity());
        var clumsy = new WeaponStats(100, PhysicalType.SEVERING, Optional.empty(), -30);
        assertEquals(-10, worn.strengthen(clumsy, Set.of()).affinity());
    }

    /** The example of the specification: 100 of raw strength, 60 %, a zone of 50 and a white edge, then an element of 20 on a zone of 20. */
    @Test
    void aWholeBlow() {
        var weapon = new WeaponStats(100, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 200)), 0);
        assertEquals(44.2f, total(weapon, Worn.NOTHING, 0.6f, 50, Critical.NONE), 0.05);
        assertEquals(44.2f, total(weapon, worn("part_breaker", 3), 0.6f, 50, Critical.NONE), 0.05, "breaking a part does not hurt more");
    }

    @Test
    void criticalHits() {
        assertEquals(66 * 1.25f, total(PLAIN, Worn.NOTHING, 1, 50, Critical.CRITICAL), 0.05);
        assertEquals(66 * 1.28f, total(PLAIN, worn("masters_blow", 1), 1, 50, Critical.CRITICAL), 0.05);
        assertEquals(66 * 1.4f, total(PLAIN, worn("masters_blow", 5), 1, 50, Critical.CRITICAL), 0.05);
        assertEquals(66, total(PLAIN, worn("masters_blow", 5), 1, 50, Critical.NONE), 0.05);
        assertEquals(66 * 0.75f, total(PLAIN, worn("masters_blow", 5), 1, 50, Critical.FEEBLE), 0.05);
        // 30 x 20 % x 1.15 of fire.
        assertEquals(66 * 1.25f + 6.9f, total(FIERY, Worn.NOTHING, 1, 50, Critical.CRITICAL), 0.11);
        assertEquals(66 * 1.25f + 6.9f * 1.21f, total(FIERY, worn("elemental_critical", 3), 1, 50, Critical.CRITICAL), 0.11);
        assertEquals(66 + 6.9f, total(FIERY, worn("elemental_critical", 3), 1, 50, Critical.NONE), 0.11);
        assertEquals(66 * 0.75f + 6.9f, total(FIERY, worn("elemental_critical", 3), 1, 50, Critical.FEEBLE), 0.11);
    }

    private static float element(WeaponStats weapon, Worn worn, Condition... active) {
        return worn.strengthen(weapon, Set.of(active)).element().map(WeaponStats.Charge::value).orElse(0f);
    }

    @Test
    void theElementGrowsUpToALimit() {
        assertEquals(340, element(FIERY, worn("fire_attack", 1), Condition.FIRE));
        assertEquals(420, element(FIERY, worn("fire_attack", 3), Condition.FIRE), 1e-3);
        assertEquals(300, element(FIERY, worn("ice_attack", 3), Condition.FIRE));
        assertEquals(0, element(PLAIN, worn("fire_attack", 3), Condition.FIRE), "no element comes from nothing");
        assertEquals(620, element(FIERY, worn(0, Map.of("fire_attack", 3, "chain", 5)), Condition.FIRE, Condition.LONG_CHAIN), 1e-3);
        assertEquals(700, FIERY.withElement(3, 100).element().orElseThrow().value(), "400 more at most");
        var strong = new WeaponStats(100, PhysicalType.SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 1000)), 0);
        assertEquals(2300, strong.withElement(3, 100).element().orElseThrow().value(), 1e-3, "or 2.3 times");
    }

    @Test
    void defenceAndResistances() {
        assertEquals(37 + 2, worn(37, Map.of("defence", 1)).defence(Set.of()));
        assertEquals(37 * 1.1f + 14, worn(37, Map.of("defence", 7)).defence(Set.of()), 1e-4);
        assertEquals(5, worn("defence", 7).resistance(Element.WATER));
        var fireproof = worn(37, Map.of("fire_resistance", 3, "defence", 7));
        assertEquals(25, fireproof.resistance(Element.FIRE));
        assertEquals(5, fireproof.resistance(Element.ICE));
        assertEquals(37 * 1.1f + 18, fireproof.defence(Set.of()), 1e-4);
        assertEquals(0.25f, Protection.resistance(200), "still bounded");
    }

    /** Its last level gives up all that the skills add, never what the pieces are worth. */
    @Test
    void theLastBreathProtectsThenNoLongerDoes() {
        var low = Set.of(Condition.LOW_HEALTH);
        assertEquals(37 + 20, worn(37, Map.of("last_breath", 1)).defence(low));
        assertEquals(37 + 40, worn(37, Map.of("last_breath", 4)).defence(low));
        var last = worn(37, Map.of("last_breath", 5, "defence", 7));
        assertEquals(37, last.defence(low), 1e-4);
        assertEquals(37 * 1.1f + 14, last.defence(Set.of()), 1e-4);
        assertEquals(130, last.strengthen(PLAIN, low).raw(), 1e-3);
    }

    /** The two skills for the stamina never add up: one is for the guard, the other for the rest. */
    @Test
    void theGuardAndTheRollPayApart() {
        var worn = worn(0, Map.of("guard", 3, "constitution", 5));
        assertEquals(12.5f, worn.cost(25));
        assertEquals(12.5f, worn.guardCost(25));
        assertEquals(25, worn("constitution", 5).guardCost(25));
        assertEquals(25, worn("guard", 3).cost(25));
        assertEquals(25 * 0.85f, worn("guard", 1).guardCost(25), 1e-4);
    }

    @Test
    void luckIsDrawnOnAQuarterOfTheBlows() {
        var worn = worn("lucky_star", 3);
        assertTrue(worn.happens(SkillParameter.SOFTENING, Set.of(), 0.2499f));
        assertEquals(false, worn.happens(SkillParameter.SOFTENING, Set.of(), 0.25f));
        assertEquals(false, Worn.NOTHING.happens(SkillParameter.SOFTENING, Set.of(), 0));
    }
}
