package dev.wyverncraft.armour.rules;

/** What the levels of the skills do. The others are only planned, see docs/talents.md. */
public final class SkillEffects {
    public static final String ATTACK = "wyverncraft:attack";
    private static final float ATTACK_PER_LEVEL = 0.03f;

    private SkillEffects() {}

    /** Multiplies the raw strength of the weapon. */
    public static float attack(int level) {
        return 1 + ATTACK_PER_LEVEL * level;
    }
}
