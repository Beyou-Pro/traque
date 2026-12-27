package dev.wyverncraft.beast.rules;

import java.util.function.DoubleSupplier;

/** How tall a Corvalith is, in blocks: at rest, from its feet to the top of its crest. */
public final class CorvalithSize {
    /** The limits of what appears by itself. Change these two, everything follows. */
    public static final float SMALLEST = 5, LARGEST = 6.6f;
    /** The height that its attacks, its boxes and its distances are written for. Not a limit: do not change it with them. */
    public static final float ORDINARY = 5.8f;

    private CorvalithSize() {}

    /** Most of them are in the middle, few are close to the limits. */
    public static float random(DoubleSupplier random) {
        double bell = (random.getAsDouble() + random.getAsDouble() + random.getAsDouble()) / 3;
        return (float) (SMALLEST + (LARGEST - SMALLEST) * bell);
    }

    /** How much bigger than the ordinary one it is. */
    public static float scale(float height) {
        return height / ORDINARY;
    }
}
