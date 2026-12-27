package dev.wyverncraft.damage.rules;

import java.util.Optional;

/**
 * @param raw      physical strength, 100 for a first weapon, on the scale of its family. Skills add to it on that scale.
 * @param type     of the blade; blows of the shoulder and the foot have their own
 * @param element  empty for most weapons
 * @param affinity chance of a critical hit in percent, or of a feeble one when negative
 * @param scale    turns that strength into damage
 */
public record WeaponStats(float raw, PhysicalType type, Optional<Charge> element, float affinity, Scale scale) {
    /** Never change a factor: a new version of it is a new name, so that the weapons that exist keep their strength. */
    public enum Scale {
        GREATSWORD_V1(1);

        public final float factor;

        Scale(float factor) {
            this.factor = factor;
        }
    }

    /** What skills can add at most to an element: these points or this factor, whichever gives more. */
    private static final float MOST_POINTS = 400, MOST_FACTOR = 2.3f;

    /** @param value as shown to players, ten times what an attack of coefficient 1 does on a zone of 100 */
    public record Charge(Element type, float value) {}

    public WeaponStats(float raw, PhysicalType type, Optional<Charge> element, float affinity) {
        this(raw, type, element, affinity, Scale.GREATSWORD_V1);
    }

    /**
     * The same weapon with more strength. The affinity stays between a sure feeble blow and a sure critical one.
     *
     * @param factor of the raw strength, before the points that are added
     * @param power  factor of the whole
     */
    public WeaponStats with(float factor, float points, float power, float moreAffinity) {
        return new WeaponStats((raw * factor + points) * power, type, element, Math.clamp(affinity + moreAffinity, -100, 100), scale);
    }

    /**
     * The same weapon with a stronger element, up to a limit. One without an element stays so.
     *
     * @param factor of the value, before the points that are added
     */
    public WeaponStats withElement(float factor, float points) {
        return new WeaponStats(raw, type, element.map(charge -> new Charge(charge.type(), Math.min(charge.value() * factor + points,
                Math.max(charge.value() + MOST_POINTS, charge.value() * MOST_FACTOR)))), affinity, scale);
    }
}
