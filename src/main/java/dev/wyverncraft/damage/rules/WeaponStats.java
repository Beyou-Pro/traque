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


    /** @param value as shown to players, ten times what an attack of coefficient 1 does on a zone of 100 */
    public record Charge(Element type, float value) {}

    public WeaponStats(float raw, PhysicalType type, Optional<Charge> element, float affinity) {
        this(raw, type, element, affinity, Scale.GREATSWORD_V1);
    }

    /**
     * The same weapon in the hands of somebody with skills.
     *
     * @param factor of the raw strength, before the points that are added
     */
    public WeaponStats with(float factor, float points, float moreAffinity) {
        return new WeaponStats(raw * factor + points, type, element, affinity + moreAffinity, scale);
    }
}
