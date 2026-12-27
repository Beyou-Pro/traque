package dev.wyverncraft.combat.rules;

/** Where the blows go when a hunter aims at a part. Plain numbers: blocks along the ground, and yaws of the game in degrees. */
public final class Aiming {
    /** Further than this, the part is no longer aimed at. The server lets a little more, for the places that differ. */
    public static final double LOST_BEYOND = 32, LEEWAY = 4;
    /** An attack that starts further than this from the part goes where the player looks. */
    public static final double GUIDES_WITHIN = 8;
    /** Right under or over the part there is no direction to it. */
    private static final double ON_THE_SPOT = 0.2;
    /** An attack that carries the player forward stops this far from the middle of the part. */
    private static final double STOPS_BEFORE = 1;

    private Aiming() {}

    /**
     * The yaw of an attack.
     *
     * @param look where the player looks, for what is too far or right on the spot
     */
    public static float yaw(double toX, double toZ, float look) {
        double distance = Math.hypot(toX, toZ);
        return distance < ON_THE_SPOT || distance > GUIDES_WITHIN ? look : (float) Math.toDegrees(Math.atan2(-toX, toZ));
    }

    /** What is left of this step forward, so that it never ends behind the part. */
    public static double step(double wanted, double distance) {
        return Math.clamp(distance - STOPS_BEFORE, 0, wanted);
    }
}
