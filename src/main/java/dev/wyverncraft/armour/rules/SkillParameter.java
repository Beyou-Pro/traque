package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;

/** What the levels of a skill change. A data pack gives the values, the code that needs one reads the {@link Worn#value total}. */
public enum SkillParameter {
    /** Points of raw strength, added after {@link #RAW_FACTOR}. */
    RAW(0, 1000, Total.SUM),
    RAW_FACTOR(0, 10, Total.PRODUCT),
    /** Factor of all the raw strength, once every point is added. */
    POWER(0, 10, Total.PRODUCT),
    /** In percent, added to that of the weapon. */
    AFFINITY(-100, 100, Total.SUM),
    /** Added to what a critical hit multiplies: 0.1 makes it 1.35 instead of 1.25. */
    CRITICAL(0, 5, Total.SUM),
    /** The same for the damage of the element, that a critical hit leaves as it is without this. */
    CRITICAL_ELEMENT(0, 5, Total.SUM),
    /** Points as they are shown, only for a weapon that has an element, after {@link #ELEMENT_FACTOR}. */
    ELEMENT(0, 1000, Total.SUM),
    ELEMENT_FACTOR(0, 10, Total.PRODUCT),
    /** Factor of the damage that counts to break a part. The creature does not suffer more. */
    BREAKING(0, 10, Total.PRODUCT),

    /** Chance in percent that a swing takes nothing from the edge. */
    EDGE_KEPT(0, 100, Total.SUM),
    /** Points of the edge that only appear with this, above the best of the others. */
    EDGE_POINTS(0, 1000, Total.SUM),
    /** Ticks that sharpening no longer takes. */
    SHARPENING_SAVED(0, 40, Total.SUM),

    /** Factor of the time that each level of a charge takes. */
    CHARGE_TIME(0.1f, 10, Total.PRODUCT),
    SHEATHE_SPEED(0.1f, 10, Total.PRODUCT),
    /** Ticks that a hunter no longer spends on the ground. */
    RISE_SAVED(0, 28, Total.SUM),
    ROLL_DISTANCE(0, 3, Total.PRODUCT),
    /** Ticks added to those where nothing touches a rolling hunter. */
    ROLL_SAFE(0, 5, Total.SUM),
    /** Factor of the price of an action that is paid at once, like the roll. */
    FIXED_COST(0, 10, Total.PRODUCT),
    /** Factor of what comes back each tick. The pause before it stays the same. */
    STAMINA_REFILL(0, 10, Total.PRODUCT),
    /** Factor of the pace at which hunting wears the stamina, 0 to stop it. */
    HUNT_WEAR(0, 10, Total.PRODUCT),
    /** Stamina that comes back at once. */
    STAMINA_BACK(0, 100, Total.SUM),

    /** Points added to both thresholds of the weapon, see {@link dev.wyverncraft.combat.rules.GuardStrength}. */
    GUARD(0, 1000, Total.SUM),
    GUARD_COST(0, 10, Total.PRODUCT),
    /** Factor of what still goes through the guard. */
    GUARD_THROUGH(0, 1, Total.PRODUCT),
    /** Part that the guard stops of the blows made to ignore it. */
    GUARD_UP(0, 1, Total.SUM),
    /** Factor of what goes through the shoulder. */
    SHOULDER_THROUGH(0, 1, Total.PRODUCT),
    /** Factor of the push of ordinary blows. */
    PUSH(0, 1, Total.PRODUCT),

    /** Points added after {@link #DEFENCE_FACTOR}. */
    DEFENCE(0, 1000, Total.SUM),
    /** Factor of the defence of the pieces. */
    DEFENCE_FACTOR(0, 10, Total.PRODUCT),
    /** Part that is kept of all that the skills add to the defence. */
    DEFENCE_KEPT(0, 1, Total.PRODUCT),
    RESISTANCE(-100, 100, Total.SUM),
    FIRE_RESISTANCE(-100, 100, Total.SUM),
    WATER_RESISTANCE(-100, 100, Total.SUM),
    THUNDER_RESISTANCE(-100, 100, Total.SUM),
    ICE_RESISTANCE(-100, 100, Total.SUM),
    VOID_RESISTANCE(-100, 100, Total.SUM),
    /** Chance in percent that a blow is softened by {@link #SOFTENED}. */
    SOFTENING(0, 100, Total.SUM),
    SOFTENED(0, 1, Total.PRODUCT),

    /** Factor of all the care received, but not of the red health. */
    HEALING(0, 10, Total.PRODUCT),
    /** Factor of what the red health gives back each second. */
    RED_HEALING(0, 100, Total.PRODUCT),
    /** Factor of how long poison lasts, 0 to never have it. */
    POISON_TIME(0, 1, Total.PRODUCT),
    /** Factor of how long the good effects of what is eaten or drunk last. */
    EFFECT_TIME(0, 10, Total.PRODUCT),
    /** Factor of the time it takes to eat or to drink. */
    EATING_TIME(0.1f, 10, Total.PRODUCT),
    /** Chance in percent to keep what was eaten or drunk. */
    LEFTOVERS(0, 100, Total.SUM),

    /** How long the {@link Condition} it is written under lasts. */
    SECONDS(0, 3600, Total.HIGHEST),
    /** Seconds before it can be earned again. */
    RECHARGE(0, 3600, Total.HIGHEST);

    /** How the values of several skills make one. */
    private enum Total { SUM, PRODUCT, HIGHEST }

    /** Bounds of what one level may say. */
    public final float least, most;
    private final Total total;

    SkillParameter(float least, float most, Total total) {
        this.least = least;
        this.most = most;
        this.total = total;
    }

    /** Whether it multiplies something. */
    public boolean isFactor() {
        return total == Total.PRODUCT;
    }

    /** The value without any skill. */
    public float neutral() {
        return isFactor() ? 1 : 0;
    }

    float combine(float one, float other) {
        return switch (total) {
            case SUM -> one + other;
            case PRODUCT -> one * other;
            case HIGHEST -> Math.max(one, other);
        };
    }

    static SkillParameter resistance(Element element) {
        return switch (element) {
            case FIRE -> FIRE_RESISTANCE;
            case WATER -> WATER_RESISTANCE;
            case THUNDER -> THUNDER_RESISTANCE;
            case ICE -> ICE_RESISTANCE;
            case VOID -> VOID_RESISTANCE;
        };
    }
}
