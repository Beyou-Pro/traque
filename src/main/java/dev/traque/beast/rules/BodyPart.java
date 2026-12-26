package dev.traque.beast.rules;

/** Where a creature is hit, and how much of the damage goes through. */
public enum BodyPart {
    HEAD(1.5f), BODY(1), ARM(0.6f);

    private final float multiplier;

    BodyPart(float multiplier) {
        this.multiplier = multiplier;
    }

    public float multiplier() {
        return multiplier;
    }

    public boolean isWeak() {
        return multiplier > 1;
    }

    public boolean isHard() {
        return multiplier < 1;
    }
}
