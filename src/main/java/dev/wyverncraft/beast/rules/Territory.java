package dev.wyverncraft.beast.rules;

/** The land of a beast around its home. Flat distances, in blocks. */
public final class Territory {
    /** It strolls this far from its home, and never fights further than the second one. */
    public static final int PATROL = 64, LIMIT = 96;
    /** On its way back, it is home once this close. */
    public static final int HOME = 24;
    /** On its way back for longer than this, it is stuck. */
    public static final int STUCK_TICKS = 90 * 20;
    /** Nobody may see how one that is stuck gets home. */
    public static final int UNSEEN_FROM = 64;
    /** Once its hunters gave up, nobody can reserve it for this long. */
    public static final int REST_TICKS = 30 * 20;

    private Territory() {}

    public static boolean isWithin(double x, double z, int distance) {
        return x * x + z * z <= (double) distance * distance;
    }
}
