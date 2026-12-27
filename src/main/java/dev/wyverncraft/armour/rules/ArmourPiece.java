package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * What one piece of armour, a talisman or a weapon gives to who wears it. A weapon only gives its skills and its sockets.
 *
 * @param defence     see {@link Protection#defence}
 * @param resistances in percent, negative for a weakness. An element left out is 0.
 * @param skills      levels given, by the id of the skill
 * @param set         id of the set it belongs to
 * @param groups      ids of its {@link ArmourGroup groups}
 */
public record ArmourPiece(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Optional<String> set,
                          List<String> groups, List<Socket> sockets) {
    public ArmourPiece {
        // Sorted, so that two equal pieces are also written the same way.
        resistances = Collections.unmodifiableMap(new TreeMap<>(resistances));
        skills = Collections.unmodifiableMap(new TreeMap<>(skills));
        // A piece counts once in a group.
        groups = groups.stream().distinct().sorted().toList();
        sockets = List.copyOf(sockets);
    }

    /** In no group, without socket. */
    public ArmourPiece(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, Optional<String> set) {
        this(defence, resistances, skills, set, List.of(), List.of());
    }
}
