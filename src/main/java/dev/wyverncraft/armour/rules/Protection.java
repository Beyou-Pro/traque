package dev.wyverncraft.armour.rules;

/** What the armour lets through. The only place where the formula is written. */
public final class Protection {
    /** The defence that halves a blow. Twice as much leaves a third of it, three times a quarter: never nothing. */
    public static final int HALVING_DEFENCE = 80;
    /** Resistance above this is lost, so that no element ever becomes harmless. A weakness at most doubles the damage. */
    public static final int MOST_RESISTANCE = 75, LEAST_RESISTANCE = -100;

    private Protection() {}

    /** Part of a blow that goes through this defence, from 1 down. */
    public static float defence(int defence) {
        return (float) HALVING_DEFENCE / (HALVING_DEFENCE + Math.max(0, defence));
    }

    /** Part of the damage of an element that goes through this resistance, above 1 when it is negative. */
    public static float resistance(int resistance) {
        return 1 - Math.clamp(resistance, LEAST_RESISTANCE, MOST_RESISTANCE) / 100f;
    }

    /** @param elemental part of the blow that is made of the element, from 0 to 1 */
    public static float of(int defence, int resistance, float elemental) {
        return defence(defence) * (1 + elemental * (resistance(resistance) - 1));
    }
}
