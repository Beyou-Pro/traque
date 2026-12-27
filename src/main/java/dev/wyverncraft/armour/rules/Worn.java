package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Everything a player wears, added up.
 *
 * @param skills levels really active, never above the highest of each skill
 * @param sets   how many pieces of each set are worn
 * @param groups how many pieces of each group are worn
 * @param values what the skills change, see {@link #value}
 */
public record Worn(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Map<String, Integer> sets,
                   Map<String, Integer> groups, Map<SkillParameter, Float> values) {
    public static final Worn NOTHING = new Worn(0, Map.of());
    /** Whatever the skills say, an action costs at least this part of its price. */
    public static final float LEAST_COST = 0.5f;

    /** What the data packs say about an id, or null when they do not know it. */
    public interface Catalogue {
        @Nullable
        Skill skill(String id);

        @Nullable
        ArmourSet set(String id);

        @Nullable
        ArmourGroup group(String id);
    }

    /** One item that is worn, with what is in its sockets. */
    public record Source(Carrier carrier, ArmourPiece piece, List<Jewel> jewels) {}

    /** Without any skill. */
    public Worn(int defence, Map<Element, Integer> resistances) {
        this(defence, resistances, Map.of(), Map.of(), Map.of(), Map.of());
    }

    /** What the catalogue does not know is ignored, and so is a skill that comes from an item of the other family. */
    public static Worn of(Collection<Source> sources, Catalogue known) {
        if (sources.isEmpty()) {
            return NOTHING;
        }
        int defence = 0;
        Map<Element, Integer> resistances = new EnumMap<>(Element.class);
        Map<String, Integer> skills = new TreeMap<>(), sets = new TreeMap<>(), groups = new TreeMap<>();
        for (Source source : sources) {
            ArmourPiece piece = source.piece();
            Predicate<Skill> works = skill -> source.carrier().admits(skill.family());
            add(skills, piece.skills(), known, works);
            for (Jewel jewel : source.jewels()) {
                add(skills, jewel.skills(), known, works.and(skill -> skill.family() == jewel.kind()));
            }
            if (source.carrier() != Carrier.WEAPON) {
                defence += piece.defence();
                piece.resistances().forEach((element, value) -> resistances.merge(element, value, Integer::sum));
            }
            if (source.carrier() == Carrier.ARMOUR) {
                piece.set().ifPresent(set -> sets.merge(set, 1, Integer::sum));
                piece.groups().forEach(group -> groups.merge(group, 1, Integer::sum));
            }
        }
        Predicate<Skill> works = skill -> Carrier.ARMOUR.admits(skill.family());
        sets.forEach((id, count) -> {
            ArmourSet set = known.set(id);
            if (set != null) {
                set.active(count).forEach(tier -> add(skills, tier.skills(), known, works));
            }
        });
        groups.forEach((id, count) -> {
            ArmourGroup group = known.group(id);
            if (group != null && count >= group.pieces()) {
                add(skills, group.skills(), known, works);
            }
        });
        // Only now: levels above the highest are lost, wherever they come from.
        skills.replaceAll((id, level) -> Math.min(level, known.skill(id).maxLevel()));
        Map<SkillParameter, Float> values = new EnumMap<>(SkillParameter.class);
        skills.forEach((id, level) -> known.skill(id).level(level)
                .forEach((parameter, value) -> values.merge(parameter, value, parameter::combine)));
        return new Worn(defence, resistances, skills, sets, groups, values);
    }

    private static void add(Map<String, Integer> total, Map<String, Integer> more, Catalogue known, Predicate<Skill> works) {
        more.forEach((id, level) -> {
            Skill skill = known.skill(id);
            if (skill != null && works.test(skill)) {
                total.merge(id, level, Integer::sum);
            }
        });
    }

    public int resistance(Element element) {
        return resistances.getOrDefault(element, 0);
    }

    /** Level of this skill, 0 without it. */
    public int level(String skill) {
        return skills.getOrDefault(skill, 0);
    }

    public int pieces(String set) {
        return sets.getOrDefault(set, 0);
    }

    /** Total of all the skills, or the neutral value. */
    public float value(SkillParameter parameter) {
        return values.getOrDefault(parameter, parameter.neutral());
    }

    /** What an action paid at once really costs. */
    public float cost(float price) {
        return price * Math.max(LEAST_COST, value(SkillParameter.FIXED_COST));
    }

    /** @param roll random number from 0 included to 1 excluded */
    public boolean keepsEdge(float roll) {
        return roll * 100 < value(SkillParameter.EDGE_KEPT);
    }
}
