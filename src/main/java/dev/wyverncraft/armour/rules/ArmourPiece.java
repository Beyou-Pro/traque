package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;

import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * What one piece of armour, or a talisman, is worth.
 *
 * @param defence     see {@link Protection#defence}
 * @param resistances in percent, negative for a weakness. An element left out is 0.
 * @param skills      levels given, by the id of the skill
 * @param set         id of the set it belongs to
 */
public record ArmourPiece(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Optional<String> set) {
    public ArmourPiece {
        // Sorted, so that two equal pieces are also written the same way.
        resistances = Collections.unmodifiableMap(new TreeMap<>(resistances));
        skills = Collections.unmodifiableMap(new TreeMap<>(skills));
    }
}
