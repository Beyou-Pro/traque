package dev.wyverncraft.damage.rules;

/** Only the physical damage changes, or elemental weapons would profit twice. */
public enum Critical {
    NONE(1), CRITICAL(1.25f), FEEBLE(0.75f);

    private final float multiplier;

    Critical(float multiplier) {
        this.multiplier = multiplier;
    }

    public float multiplier() {
        return multiplier;
    }

    /** @param roll random number from 0 included to 1 excluded */
    public static Critical roll(float affinity, float roll) {
        return roll * 100 >= Math.min(100, Math.abs(affinity)) ? NONE : affinity > 0 ? CRITICAL : FEEBLE;
    }
}
