package dev.wyverncraft.armour.rules;

import java.util.List;
import java.util.Map;

/**
 * @param levels what each level does and when, the first one first. A level replaces those below it.
 */
public record Skill(SkillFamily family, List<Map<Condition, Map<SkillParameter, Float>>> levels) {
    public int maxLevel() {
        return levels.size();
    }

    /** @param level from 1 to {@link #maxLevel} */
    public Map<Condition, Map<SkillParameter, Float>> level(int level) {
        return levels.get(level - 1);
    }
}
