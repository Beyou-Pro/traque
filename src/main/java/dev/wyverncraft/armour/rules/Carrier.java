package dev.wyverncraft.armour.rules;

import java.util.List;

/** What brings a skill to the hunter, and the families that work from there. */
public enum Carrier {
    WEAPON(SkillFamily.WEAPON), ARMOUR(SkillFamily.ARMOUR), TALISMAN(SkillFamily.WEAPON, SkillFamily.ARMOUR);

    private final List<SkillFamily> families;

    Carrier(SkillFamily... families) {
        this.families = List.of(families);
    }

    public boolean admits(SkillFamily family) {
        return families.contains(family);
    }
}
