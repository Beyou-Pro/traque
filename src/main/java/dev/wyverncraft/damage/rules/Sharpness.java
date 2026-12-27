package dev.wyverncraft.damage.rules;

/** State of an edge, from the worst to the best. It multiplies what the blade does, apart from everything else. */
public enum Sharpness {
    RED(0.5f, 0.25f), ORANGE(0.75f, 0.5f), YELLOW(1, 0.75f), GREEN(1.05f, 1), BLUE(1.2f, 1.0625f), WHITE(1.32f, 1.15f);

    private final float physical, elemental;

    Sharpness(float physical, float elemental) {
        this.physical = physical;
        this.elemental = elemental;
    }

    public float physical() {
        return physical;
    }

    public float elemental() {
        return elemental;
    }
}
