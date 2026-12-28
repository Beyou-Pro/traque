package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.WeaponStats;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Predicate;

/**
 * Everything a player wears, added up.
 *
 * @param skills levels really active, never above the highest of each skill
 * @param sets   how many pieces of each set are worn
 * @param groups how many pieces of each group are worn
 * @param values what the skills change and when, see {@link #value}
 */
public record Worn(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Map<String, Integer> sets,
                   Map<String, Integer> groups, Map<Condition, Map<SkillParameter, Float>> values) {
    public static final Worn NOTHING = new Worn(0, Map.of());
    /** Whatever the skills say, an action costs at least this part of its price. */
    public static final float LEAST_COST = 0.5f;
    private static final int TICKS_PER_SECOND = 20;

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
            add(skills, levels(source, known));
            if (source.carrier() != Carrier.WEAPON) {
                defence += piece.defence();
                piece.resistances().forEach((element, value) -> resistances.merge(element, value, Integer::sum));
            }
            if (source.carrier() == Carrier.ARMOUR) {
                piece.set().ifPresent(set -> sets.merge(set, 1, Integer::sum));
                piece.groups().forEach(group -> groups.merge(group, 1, Integer::sum));
            }
        }
        sets.forEach((id, count) -> add(skills, setLevels(id, count, known)));
        groups.forEach((id, count) -> add(skills, groupLevels(id, count, known)));
        // Only now: levels above the highest are lost, wherever they come from.
        skills.replaceAll((id, level) -> Math.min(level, known.skill(id).maxLevel()));
        Map<Condition, Map<SkillParameter, Float>> values = new EnumMap<>(Condition.class);
        skills.forEach((id, level) -> known.skill(id).level(level).forEach((condition, changes) -> {
            var total = values.computeIfAbsent(condition, any -> new EnumMap<>(SkillParameter.class));
            changes.forEach((parameter, value) -> total.merge(parameter, value, parameter::combine));
        }));
        return new Worn(defence, resistances, skills, sets, groups, values);
    }

    /** What one item gives with its jewels, however high the total is. */
    public static Map<String, Integer> levels(Source source, Catalogue known) {
        Map<String, Integer> levels = new TreeMap<>();
        Predicate<Skill> works = skill -> source.carrier().admits(skill.family());
        add(levels, source.piece().skills(), known, works);
        for (Jewel jewel : source.jewels()) {
            add(levels, jewel.skills(), known, works.and(skill -> skill.family() == jewel.kind()));
        }
        return levels;
    }

    /** What this many pieces of a set give. */
    public static Map<String, Integer> setLevels(String id, int count, Catalogue known) {
        Map<String, Integer> levels = new TreeMap<>();
        ArmourSet set = known.set(id);
        if (set != null) {
            set.active(count).forEach(tier -> add(levels, tier.skills(), known, skill -> Carrier.ARMOUR.admits(skill.family())));
        }
        return levels;
    }

    /** What this many pieces of a group give. */
    public static Map<String, Integer> groupLevels(String id, int count, Catalogue known) {
        Map<String, Integer> levels = new TreeMap<>();
        ArmourGroup group = known.group(id);
        if (group != null && count >= group.pieces()) {
            add(levels, group.skills(), known, skill -> Carrier.ARMOUR.admits(skill.family()));
        }
        return levels;
    }

    private static void add(Map<String, Integer> total, Map<String, Integer> more) {
        more.forEach((id, level) -> total.merge(id, level, Integer::sum));
    }

    private static void add(Map<String, Integer> total, Map<String, Integer> more, Catalogue known, Predicate<Skill> works) {
        more.forEach((id, level) -> {
            Skill skill = known.skill(id);
            if (skill != null && works.test(skill)) {
                total.merge(id, level, Integer::sum);
            }
        });
    }

    /** Level of this skill, 0 without it. */
    public int level(String skill) {
        return skills.getOrDefault(skill, 0);
    }

    public int pieces(String set) {
        return sets.getOrDefault(set, 0);
    }

    /** Total of all the skills, or the neutral value. The only place where they meet. */
    public float value(SkillParameter parameter, Set<Condition> active) {
        float total = parameter.neutral();
        for (var part : values.entrySet()) {
            Float value = part.getKey() == Condition.ALWAYS || active.contains(part.getKey()) ? part.getValue().get(parameter) : null;
            total = value == null ? total : parameter.combine(total, value);
        }
        return total;
    }

    /** Of what always works. */
    public float value(SkillParameter parameter) {
        return value(parameter, Set.of());
    }

    /** Whether some skill waits for this. */
    public boolean awaits(Condition condition) {
        return values.containsKey(condition);
    }

    /** How long this lasts once it begins, 0 when no skill waits for it. */
    public int ticks(Condition condition) {
        return ticks(condition, SkillParameter.SECONDS);
    }

    /** How long before it can be earned again. */
    public int recharge(Condition condition) {
        return ticks(condition, SkillParameter.RECHARGE);
    }

    private int ticks(Condition condition, SkillParameter seconds) {
        return Math.round(TICKS_PER_SECOND * values.getOrDefault(condition, Map.of()).getOrDefault(seconds, 0f));
    }

    /** With what the skills add to it. */
    public float defence(Set<Condition> active) {
        float more = defence * value(SkillParameter.DEFENCE_FACTOR, active) + value(SkillParameter.DEFENCE, active) - defence;
        return defence + more * value(SkillParameter.DEFENCE_KEPT, active);
    }

    /** With what the skills add to it. */
    public float resistance(Element element) {
        return resistances.getOrDefault(element, 0) + value(SkillParameter.RESISTANCE) + value(SkillParameter.resistance(element));
    }

    /** This weapon in the hands of the hunter, for one blow. */
    public WeaponStats strengthen(WeaponStats weapon, Set<Condition> active) {
        return weapon.with(value(SkillParameter.RAW_FACTOR, active), value(SkillParameter.RAW, active), value(SkillParameter.POWER, active),
                        value(SkillParameter.AFFINITY, active))
                .withElement(value(SkillParameter.ELEMENT_FACTOR, active), value(SkillParameter.ELEMENT, active));
    }

    /** What an action paid at once really costs. */
    public float cost(float price) {
        return price * Math.max(LEAST_COST, value(SkillParameter.FIXED_COST));
    }

    /** What the guard really pays. The skills for the other actions do not count. */
    public float guardCost(float price) {
        return price * Math.max(LEAST_COST, value(SkillParameter.GUARD_COST));
    }

    /**
     * Whether something that happens this often does, this time.
     *
     * @param chance in percent
     * @param roll   random number from 0 included to 1 excluded
     */
    public boolean happens(SkillParameter chance, Set<Condition> active, float roll) {
        return roll * 100 < value(chance, active);
    }
}
