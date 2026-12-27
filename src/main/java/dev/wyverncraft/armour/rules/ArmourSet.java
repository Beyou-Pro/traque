package dev.wyverncraft.armour.rules;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** What wearing several pieces of one set gives, from the fewest pieces to the most. Every bonus that is reached counts. */
public record ArmourSet(List<Bonus> bonuses) {
    /**
     * @param pieces how many have to be worn
     * @param skills levels given, on top of those of the pieces and of the smaller bonuses
     */
    public record Bonus(int pieces, Map<String, Integer> skills) {
        public Bonus {
            skills = Collections.unmodifiableMap(new TreeMap<>(skills));
        }
    }

    public ArmourSet {
        bonuses = bonuses.stream().sorted(Comparator.comparingInt(Bonus::pieces)).toList();
    }
}
