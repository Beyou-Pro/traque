package dev.wyverncraft.vitals.rules;

/**
 * The part of the lost health that comes back by itself.
 *
 * @param amount still to come back
 * @param pause  ticks left before the next point
 */
public record RedHealth(float amount, int pause) {
    public static final RedHealth NONE = new RedHealth(0, 0);
    private static final float SHARE = 0.5f;
    private static final int FIRST_TICKS = 60, NEXT_TICKS = 20;
    private static final float POINT = 1;

    public RedHealth {
        amount = amount > 0 ? amount : 0;
        pause = amount > 0 ? Math.clamp(pause, 0, FIRST_TICKS) : 0;
    }

    /**
     * @param lost    health that a blow has really taken, once the absorption is gone
     * @param missing health to the maximum after it
     */
    public RedHealth hit(float lost, float missing) {
        return lost > 0 ? new RedHealth(Math.min(amount + lost * SHARE, missing), FIRST_TICKS) : this;
    }

    /** Any other healing takes from what was to come back. */
    public RedHealth clip(float missing) {
        return amount > missing ? new RedHealth(missing, pause) : this;
    }

    /**
     * Health to give back during this tick.
     *
     * @param speed factor of what comes back each second
     */
    public float healed(float speed) {
        return pause > 0 ? 0 : Math.min(POINT * speed, amount);
    }

    /** One tick later, {@link #healed} being given. */
    public RedHealth tick(float speed) {
        return pause > 0 ? new RedHealth(amount, pause - 1) : new RedHealth(amount - healed(speed), NEXT_TICKS - 1);
    }
}
