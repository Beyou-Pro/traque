package dev.wyverncraft.beast.rules;

import java.util.function.DoubleSupplier;

/**
 * How tall a species is, in blocks: at rest, from its feet to its top.
 *
 * @param smallest what appears by itself is between this one and {@code largest}
 * @param ordinary the height that its attacks, its boxes and its distances are written for. Not a limit.
 */
public record BeastSize(float smallest, float ordinary, float largest) {
    /** Most of them are in the middle, few are close to the limits. */
    public float random(DoubleSupplier random) {
        double bell = (random.getAsDouble() + random.getAsDouble() + random.getAsDouble()) / 3;
        return (float) (smallest + (largest - smallest) * bell);
    }

    /** How much bigger than the ordinary one it is. */
    public float scale(float height) {
        return height / ordinary;
    }
}
