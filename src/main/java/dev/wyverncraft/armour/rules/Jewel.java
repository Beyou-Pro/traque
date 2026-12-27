package dev.wyverncraft.armour.rules;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

/** @param skills levels given, by the id of the skill. Those of the other family do nothing. */
public record Jewel(SkillFamily kind, int tier, Map<String, Integer> skills) {
    public Jewel {
        skills = Collections.unmodifiableMap(new TreeMap<>(skills));
    }
}
