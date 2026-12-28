package dev.wyverncraft.combat.rules;

import dev.wyverncraft.combat.rules.BladePath.Blade;

/** A straight blade held at arm's length by somebody who turns it around the shoulder or the waist. */
final class Arm {
    // Distances from the body, along the blade. The tip is where the visible blade ends.
    private static final double HILT = 0.6, TIP = 2.6;
    private static final double SHOULDER_HEIGHT = 1.4, WAIST_HEIGHT = 1;
    /** Angles above the horizon in front of the player: past 90 degrees the blade is behind. */
    static final double BEHIND = Math.toRadians(135), GROUND = -Math.asin((SHOULDER_HEIGHT - 0.05) / TIP);

    private Arm() {}

    static Blade upright(double angle) {
        double up = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(0, SHOULDER_HEIGHT + HILT * up, HILT * forward, 0, SHOULDER_HEIGHT + TIP * up, TIP * forward);
    }

    static Blade flat(double angle) {
        double left = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(HILT * left, WAIST_HEIGHT, HILT * forward, TIP * left, WAIST_HEIGHT, TIP * forward);
    }
}
