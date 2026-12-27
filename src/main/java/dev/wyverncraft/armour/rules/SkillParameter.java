package dev.wyverncraft.armour.rules;

/** What the levels of a skill change. A data pack gives the values, the code that needs one reads the {@link Worn#value total}. */
public enum SkillParameter {
    /** Points of raw strength, added after {@link #RAW_FACTOR}. */
    RAW(0, 1000, false),
    RAW_FACTOR(0, 10, true),
    /** In percent, added to that of the weapon. */
    AFFINITY(-100, 100, false),
    /** Chance in percent that a swing takes nothing from the edge. */
    EDGE_KEPT(0, 100, false),
    /** Factor of the price of an action that is paid at once, like the roll. */
    FIXED_COST(0, 10, true),
    /** Factor of what comes back each tick. The pause before it stays the same. */
    STAMINA_REFILL(0, 10, true);

    /** Bounds of what one level may say. */
    public final float least, most;
    private final boolean factor;

    SkillParameter(float least, float most, boolean factor) {
        this.least = least;
        this.most = most;
        this.factor = factor;
    }

    /** The value without any skill. */
    public float neutral() {
        return factor ? 1 : 0;
    }

    float combine(float one, float other) {
        return factor ? one * other : one + other;
    }
}
