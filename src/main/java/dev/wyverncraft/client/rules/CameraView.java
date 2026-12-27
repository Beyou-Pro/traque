package dev.wyverncraft.client.rules;

/**
 * Where the camera stands behind the hunter, in blocks.
 *
 * @param distance behind
 * @param height   above the eyes, when the hunter looks straight ahead
 * @param side     to the right
 */
public record CameraView(double distance, double height, double side) {
    /** The third person of the game. */
    public static final CameraView GAME = new CameraView(4, 0, 0);
    /** In the eyes: where the change from the first person begins. */
    public static final CameraView EYES = new CameraView(0, 0, 0);

    private static final double HALF_LIFE = 0.09, CLOSE = 0.01;
    /** The camera looks at what is this far in front of the hunter. */
    private static final double LOOKS_AHEAD = 4;
    /** With less room behind than the first, it rises, all the way at the second: the hunter and the blade would fill the view. */
    private static final double SQUEEZED_BELOW = 2.2, SQUEEZED = 0.8, OVER_THE_HEAD = 1.4;

    /** On its way to another view. */
    public CameraView towards(CameraView view, double seconds) {
        return new CameraView(Ease.towards(distance, view.distance, HALF_LIFE, seconds, CLOSE),
                Ease.towards(height, view.height, HALF_LIFE, seconds, CLOSE), Ease.towards(side, view.side, HALF_LIFE, seconds, CLOSE));
    }

    /** Degrees that the camera looks down more than the hunter. A high camera would see nothing but the horizon without it. */
    public double tilt(double pitch) {
        return tilt() * Math.cos(Math.toRadians(pitch));
    }

    private double tilt() {
        return Math.toDegrees(Math.atan2(height, distance + LOOKS_AHEAD));
    }

    /** The point the camera turns around, above the eyes. The tilt itself gives the rest of the height. */
    public double pivot() {
        return height - distance * Math.sin(Math.toRadians(tilt()));
    }

    /** Blocks to rise from the place this far behind, when a wall leaves no more room than that. */
    public double rise(double behind) {
        double squeezed = Math.clamp((Math.min(distance, SQUEEZED_BELOW) - behind) / (SQUEEZED_BELOW - SQUEEZED), 0, 1);
        return squeezed * Math.max(0, OVER_THE_HEAD - pivot() - behind * Math.sin(Math.toRadians(tilt())));
    }
}
