package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;

/** Where what hurts is, from the first tick that hurts to the last one. Write your own, or start from one of these. */
@AddonApi
@FunctionalInterface
public interface BladePath {
    /** One moment, in blocks from the feet of the player: x to the left, y up, z forward. Everything between the two ends hurts. */
    record Blade(double hiltX, double hiltY, double hiltZ, double tipX, double tipY, double tipZ) {}

    /** @param progress from 0 to 1. The path must be continuous: the game looks between two ticks too. */
    Blade at(double progress);

    /** From behind the head down to the ground in front. */
    static BladePath falling() {
        return progress -> Arm.upright(Arm.BEHIND + (Arm.GROUND - Arm.BEHIND) * progress);
    }

    /** From the ground in front up to behind the head. */
    static BladePath rising() {
        return progress -> Arm.upright(Arm.GROUND + (Arm.BEHIND - Arm.GROUND) * progress);
    }

    /** From right to left at the height of the waist, as far on both sides of straight ahead. */
    static BladePath level(double halfAngleInDegrees) {
        double halfAngle = Math.toRadians(halfAngleInDegrees);
        return progress -> Arm.flat(halfAngle * (2 * progress - 1));
    }

    /** From right to left just above the ground, as far on both sides of straight ahead. */
    static BladePath low(double halfAngleInDegrees) {
        double halfAngle = Math.toRadians(halfAngleInDegrees);
        return progress -> Arm.flat(halfAngle * (2 * progress - 1), Arm.ANKLE_HEIGHT);
    }

    /** {@link #level}, from left to right. */
    static BladePath backhand(double halfAngleInDegrees) {
        BladePath forehand = level(halfAngleInDegrees);
        return progress -> forehand.at(1 - progress);
    }

    /** Whole turns at the height of the waist, from the right. */
    static BladePath turning(int turns) {
        return progress -> Arm.flat(2 * Math.PI * (turns * progress - 0.25));
    }

    /** Whole turns like a wheel, from behind the head and down in front. */
    static BladePath rolling(int turns) {
        return progress -> Arm.upright(Arm.BEHIND - 2 * Math.PI * turns * progress);
    }

    /** A moment of a path given by some of its moments: the time counts in any unit. */
    record Key(double time, Blade blade) {}

    /** Straight from each of these moments to the next one, in their order. */
    static BladePath through(Key... keys) {
        double first = keys[0].time, whole = keys[keys.length - 1].time - first;
        return progress -> {
            double time = first + whole * progress;
            int next = 1;
            while (next < keys.length - 1 && keys[next].time < time) {
                next++;
            }
            Blade a = keys[next - 1].blade, b = keys[next].blade;
            double part = Math.clamp((time - keys[next - 1].time) / (keys[next].time - keys[next - 1].time), 0.0, 1.0);
            return new Blade(mix(a.hiltX, b.hiltX, part), mix(a.hiltY, b.hiltY, part), mix(a.hiltZ, b.hiltZ, part),
                    mix(a.tipX, b.tipX, part), mix(a.tipY, b.tipY, part), mix(a.tipZ, b.tipZ, part));
        };
    }

    private static double mix(double a, double b, double part) {
        return a + (b - a) * part;
    }

    /** A short bar across the body, pushed forward: a shoulder, a foot. */
    static BladePath pushed(double halfWidth, double height, double from, double to) {
        return progress -> {
            double forward = from + (to - from) * progress;
            return new Blade(-halfWidth, height, forward, halfWidth, height, forward);
        };
    }
}
