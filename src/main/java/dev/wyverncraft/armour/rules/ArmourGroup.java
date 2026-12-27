package dev.wyverncraft.armour.rules;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** Pieces that go together across several sets. Enough of them give these levels, once. */
public record ArmourGroup(int pieces, Map<String, Integer> skills) {
    public ArmourGroup {
        skills = Collections.unmodifiableMap(new TreeMap<>(skills));
    }
}
