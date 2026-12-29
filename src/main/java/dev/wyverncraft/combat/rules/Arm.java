package dev.wyverncraft.combat.rules;

import dev.wyverncraft.combat.rules.BladePath.Blade;

/** A straight blade held at arm's length by somebody who turns it around the shoulder or the waist. */
final class Arm {
    // Distances from the body, along the blade. The tip is where the visible blade ends.
    private static final double HILT = 0.6, TIP = 2.6;
    private static final double SHOULDER_HEIGHT = 1.4, WAIST_HEIGHT = 1;
    static final double ANKLE_HEIGHT = 0.3;
    /** Angles above the horizon in front of the player: past 90 degrees the blade is behind. */
    static final double BEHIND = Math.toRadians(135), GROUND = -Math.asin((SHOULDER_HEIGHT - 0.05) / TIP);

    private Arm() {}

    static Blade upright(double angle) {
        double up = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(0, SHOULDER_HEIGHT + HILT * up, HILT * forward, 0, SHOULDER_HEIGHT + TIP * up, TIP * forward);
    }

    static Blade flat(double angle) {
        return flat(angle, WAIST_HEIGHT);
    }

    static Blade flat(double angle, double height) {
        double left = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(HILT * left, height, HILT * forward, TIP * left, height, TIP * forward);
    }
}
