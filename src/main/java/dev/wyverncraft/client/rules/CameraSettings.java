package dev.wyverncraft.client.rules;

/**
 * What the player chose for the camera.
 *
 * @param side        blocks to the right of the hunter, negative to the left
 * @param fieldOfView in degrees, or {@link #SAME_AS_GAME}
 * @param switches    whether drawing the weapon changes the view by itself
 */
public record CameraSettings(double distance, double height, double side, int fieldOfView, Active active, boolean switches, Follow follow) {
    public static final double CLOSEST = 2, FARTHEST = 10, HIGHEST = 3, WIDEST_SIDE = 3;
    public static final int NARROWEST = 60, WIDEST = 110, SAME_AS_GAME = 0;
    /** From the middle of the hunter to a camera over the shoulder. */
    private static final double SHOULDER = 1.1;

    /** When the hunting view replaces the third person of the game. */
    public enum Active {
        WEAPON_OUT, ALWAYS
    }

    /** What the view does with the part aimed at. */
    public enum Follow {
        NO, SOFT, LOCKED
    }

    public enum Preset {
        SHOULDER(3, 0.5, CameraSettings.SHOULDER), HUNT(5, 1.4, CameraSettings.SHOULDER), WIDE(7.5, 3, 0);

        private final double distance, height, side;

        Preset(double distance, double height, double side) {
            this.distance = distance;
            this.height = height;
            this.side = side;
        }
    }

    public static final CameraSettings DEFAULT = new CameraSettings(Preset.HUNT.distance, Preset.HUNT.height, Preset.HUNT.side, SAME_AS_GAME,
            Active.WEAPON_OUT, true, Follow.NO);

    /** Whatever a file says, what is used is within the limits. */
    public CameraSettings {
        distance = round(Math.clamp(distance, CLOSEST, FARTHEST));
        height = round(Math.clamp(height, 0, HIGHEST));
        side = round(Math.clamp(side, -WIDEST_SIDE, WIDEST_SIDE));
        fieldOfView = fieldOfView == SAME_AS_GAME ? SAME_AS_GAME : Math.clamp(fieldOfView, NARROWEST, WIDEST);
    }

    /** The steps of a slider do not fall exactly on the numbers of the presets. */
    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    public CameraView view() {
        return new CameraView(distance, height, side);
    }

    /** Over a shoulder, it stays on the one the player chose. */
    public CameraSettings with(Preset preset) {
        double kept = side < 0 ? -preset.side : preset.side;
        return new CameraSettings(preset.distance, preset.height, kept, fieldOfView, active, switches, follow);
    }

    public boolean is(Preset preset) {
        return equals(with(preset));
    }

    /** As far on the other side, or over the right shoulder from the middle. */
    public CameraSettings otherShoulder() {
        return withSide(side == 0 ? SHOULDER : -side);
    }

    public CameraSettings withDistance(double value) {
        return new CameraSettings(value, height, side, fieldOfView, active, switches, follow);
    }

    public CameraSettings withHeight(double value) {
        return new CameraSettings(distance, value, side, fieldOfView, active, switches, follow);
    }

    public CameraSettings withSide(double value) {
        return new CameraSettings(distance, height, value, fieldOfView, active, switches, follow);
    }

    public CameraSettings withFieldOfView(int value) {
        return new CameraSettings(distance, height, side, value, active, switches, follow);
    }

    public CameraSettings withActive(Active value) {
        return new CameraSettings(distance, height, side, fieldOfView, value, switches, follow);
    }

    public CameraSettings withSwitches(boolean value) {
        return new CameraSettings(distance, height, side, fieldOfView, active, value, follow);
    }

    public CameraSettings withFollow(Follow value) {
        return new CameraSettings(distance, height, side, fieldOfView, active, switches, value);
    }
}
