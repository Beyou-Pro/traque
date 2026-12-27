package dev.wyverncraft.client.rules;

/** How the view turns towards the part aimed at. Angles in degrees; both ways of following share it. */
public final class Following {
    /** Soft: the mouse has been still for this long, then the view takes this long to turn at its full pace. */
    private static final double STILL_FOR = 0.4, STARTS_IN = 0.6;
    /** Soft: this close to the part, nothing moves. */
    private static final double NEAR_ENOUGH = 4;
    private static final double SOFT_HALF_LIFE = 0.45, SOFT_FASTEST = 60;
    private static final double LOCKED_HALF_LIFE = 0.08, LOCKED_FASTEST = 420;
    /** Locked: how far the mouse can shift the view from the part, and how fast it comes back. */
    private static final double MOST_YAW = 20, MOST_PITCH = 12, BACK_HALF_LIFE = 0.5;

    private double still, shiftYaw, shiftPitch;

    /** The hand moved the mouse. Soft: the view is theirs. */
    public void touched() {
        still = 0;
    }

    /** The same while locked: it only shifts the view a little. */
    public void shift(double yaw, double pitch) {
        still = 0;
        shiftYaw = Math.clamp(shiftYaw + yaw, -MOST_YAW, MOST_YAW);
        shiftPitch = Math.clamp(shiftPitch + pitch, -MOST_PITCH, MOST_PITCH);
    }

    /**
     * What to turn by during this frame, yaw then pitch.
     *
     * @param yaw   from the middle of the screen to the part
     * @param pitch the same, positive down
     */
    public double[] turn(CameraSettings.Follow follow, double yaw, double pitch, double seconds) {
        still += seconds;
        return switch (follow) {
            case NO -> new double[2];
            case SOFT -> {
                double pace = Math.clamp((still - STILL_FOR) / STARTS_IN, 0, 1), far = Math.hypot(yaw, pitch);
                double part = far <= NEAR_ENOUGH ? 0 : (far - NEAR_ENOUGH) / far * pace;
                yield new double[] {Ease.step(yaw * part, SOFT_HALF_LIFE, SOFT_FASTEST, seconds),
                        Ease.step(pitch * part, SOFT_HALF_LIFE, SOFT_FASTEST, seconds)};
            }
            case LOCKED -> {
                if (still > STILL_FOR) {
                    shiftYaw = Ease.towards(shiftYaw, 0, BACK_HALF_LIFE, seconds);
                    shiftPitch = Ease.towards(shiftPitch, 0, BACK_HALF_LIFE, seconds);
                }
                yield new double[] {Ease.step(yaw + shiftYaw, LOCKED_HALF_LIFE, LOCKED_FASTEST, seconds),
                        Ease.step(pitch + shiftPitch, LOCKED_HALF_LIFE, LOCKED_FASTEST, seconds)};
            }
        };
    }

    public void forget() {
        still = 0;
        shiftYaw = 0;
        shiftPitch = 0;
    }
}
