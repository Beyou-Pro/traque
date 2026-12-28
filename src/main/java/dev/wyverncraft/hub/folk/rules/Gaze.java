package dev.wyverncraft.hub.folk.rules;

/** Where the head of somebody who never turns their body goes, in degrees. */
public final class Gaze {
    /** How far, in blocks, somebody is noticed. */
    public static final double NEAR = 6;
    /** How far the head turns, and from where it gives up on who is behind. */
    static final float MOST = 70, BEHIND = 120, MOST_PITCH = 35;
    private static final float SPEED = 9;

    private Gaze() {}

    /** The yaw that looks that way. */
    public static float yaw(double x, double z) {
        return (float) Math.toDegrees(Math.atan2(-x, z));
    }

    /** The next yaw of the head, on its way to {@code wanted}, or back to the front when that is behind. */
    public static float turn(float body, float head, float wanted) {
        float aside = wrap(wanted - body), now = wrap(head - body);
        float to = Math.abs(aside) > BEHIND ? 0 : clamp(aside, MOST);
        return body + now + clamp(to - now, SPEED);
    }

    /** @param up how much higher than the eyes, and {@code away} how far along the ground */
    public static float pitch(double up, double away) {
        return clamp((float) -Math.toDegrees(Math.atan2(up, away)), MOST_PITCH);
    }

    public static float nod(float now, float wanted) {
        return now + clamp(wanted - now, SPEED);
    }

    private static float clamp(float value, float most) {
        return Math.clamp(value, -most, most);
    }

    private static float wrap(float degrees) {
        float turn = degrees % 360;
        return turn >= 180 ? turn - 360 : turn < -180 ? turn + 360 : turn;
    }
}
