package dev.wyverncraft.beast.rules;

/** The rage of one Galevolt: twice in a fight, once for each share of its health that is gone. */
public final class GalevoltTemper {
    public static final int RAGE_TICKS = 60 * 20;
    /** Shares of its health under which it rages. */
    private static final float[] BELOW = {0.6f, 0.25f};

    private int ticksLeft, rages;

    public boolean isEnraged() {
        return ticksLeft > 0;
    }

    /**
     * One tick.
     *
     * @param health share of its health that is left
     * @return whether a rage has just begun
     */
    public boolean tick(float health) {
        ticksLeft = Math.max(0, ticksLeft - 1);
        int due = 0;
        for (float below : BELOW) {
            due += health <= below ? 1 : 0;
        }
        if (due <= rages) {
            return false;
        }
        rages = due;
        ticksLeft = RAGE_TICKS;
        return true;
    }

    /** Its hunters gave up and it has all its health again. */
    public void calm() {
        ticksLeft = rages = 0;
    }

    /** To save it. */
    public int[] save() {
        return new int[] {ticksLeft, rages};
    }

    public void load(int[] saved) {
        if (saved.length == 2) {
            ticksLeft = saved[0];
            rages = saved[1];
        }
    }
}
