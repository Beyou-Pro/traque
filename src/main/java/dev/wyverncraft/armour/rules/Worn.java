package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * Everything a player wears, added up.
 *
 * @param skills levels really active, never above the highest of each skill
 * @param sets   how many pieces of each set are worn
 */
public record Worn(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Map<String, Integer> sets) {
    public static final Worn NOTHING = new Worn(0, Map.of(), Map.of(), Map.of());

    /**
     * @param highest the highest level of a skill, 0 for one that does not exist: it is ignored
     * @param known   the set of this id, or null
     */
    public static Worn of(Collection<ArmourPiece> pieces, ToIntFunction<String> highest, Function<String, ArmourSet> known) {
        if (pieces.isEmpty()) {
            return NOTHING;
        }
        int defence = 0;
        Map<Element, Integer> resistances = new EnumMap<>(Element.class);
        Map<String, Integer> skills = new TreeMap<>(), sets = new TreeMap<>();
        for (ArmourPiece piece : pieces) {
            defence += piece.defence();
            add(resistances, piece.resistances());
            add(skills, piece.skills());
            piece.set().ifPresent(set -> sets.merge(set, 1, Integer::sum));
        }
        sets.forEach((id, count) -> {
            ArmourSet set = known.apply(id);
            if (set != null) {
                set.bonuses().stream().filter(bonus -> count >= bonus.pieces()).forEach(bonus -> add(skills, bonus.skills()));
            }
        });
        // Only now: levels above the highest are lost, wherever they come from.
        skills.replaceAll((skill, level) -> Math.min(level, highest.applyAsInt(skill)));
        skills.values().removeIf(level -> level <= 0);
        return new Worn(defence, resistances, skills, sets);
    }

    private static <K> void add(Map<K, Integer> total, Map<K, Integer> more) {
        more.forEach((key, value) -> total.merge(key, value, Integer::sum));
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
}
