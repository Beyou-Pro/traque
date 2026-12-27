package dev.wyverncraft.armour.rules;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * What wearing several pieces of one set gives.
 *
 * @param tiers     from the fewest pieces to the most
 * @param replacing whether only the highest tier that is reached counts. In the files of 0.8.0, all of them add up.
 */
public record ArmourSet(List<Tier> tiers, boolean replacing) {
    /**
     * @param pieces how many have to be worn
     * @param skills levels given, on top of those of the pieces
     */
    public record Tier(int pieces, Map<String, Integer> skills) {
        public Tier {
            skills = Collections.unmodifiableMap(new TreeMap<>(skills));
        }
    }

    public ArmourSet {
        tiers = tiers.stream().sorted(Comparator.comparingInt(Tier::pieces)).toList();
    }

    /** The tiers that count with this many pieces. */
    public List<Tier> active(int pieces) {
        var reached = tiers.stream().filter(tier -> pieces >= tier.pieces()).toList();
        return replacing && !reached.isEmpty() ? List.of(reached.getLast()) : reached;
    }
}
