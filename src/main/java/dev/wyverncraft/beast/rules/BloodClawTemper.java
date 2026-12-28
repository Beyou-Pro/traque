package dev.wyverncraft.beast.rules;

/** The scarlet fury of one BloodClaw, the exhaustion that follows, and its only feast. */
public final class BloodClawTemper {
    /** The order is the one sent to clients: add at the end. */
    public enum Mood {
        ORDINARY, FURY, TIRED
    }

    /** What has just begun. */
    public enum Turn {
        NOTHING, RAGES, TIRES, RECOVERS, STARVES
    }

    public static final int FURY_TICKS = 45 * 20, TIRED_TICKS = 15 * 20;
    /** One fury for each of these shares of its health that is gone. */
    private static final float SHARE = 0.25f;
    private static final int MOST = 3;
    private static final float FEASTS_BELOW = 0.4f;
    public static final float DYING_BELOW = 0.1f;

    private Mood mood = Mood.ORDINARY;
    private int ticksLeft, furies;
    private boolean feasted, fed;

    public Mood mood() {
        return mood;
    }

    /** Its fury comes from its feast. */
    public boolean isFed() {
        return fed && mood == Mood.FURY;
    }

    /** One tick. {@code health} is the share of its health that is left. */
    public Turn tick(float health) {
        if (mood != Mood.ORDINARY && --ticksLeft <= 0) {
            boolean raged = mood == Mood.FURY;
            mood = raged ? Mood.TIRED : Mood.ORDINARY;
            ticksLeft = raged ? TIRED_TICKS : 0;
            fed = false;
            if (!raged && !feasted && health < FEASTS_BELOW) {
                feasted = true;
                return Turn.STARVES;
            }
            return raged ? Turn.TIRES : Turn.RECOVERS;
        }
        int gone = gone(health);
        if (mood == Mood.ORDINARY && gone > furies) {
            furies = gone;
            rage();
            return Turn.RAGES;
        }
        return Turn.NOTHING;
    }

    /** Furies that this health calls for. */
    private static int gone(float health) {
        return Math.min(MOST, (int) ((1 - health) / SHARE + 1e-4));
    }

    /** Of its fury or of its exhaustion. */
    public int ticksLeft() {
        return ticksLeft;
    }

    /** Whatever it was. What its health already called for does not come on top of it. */
    public void force(Mood to, float health) {
        mood = to;
        ticksLeft = switch (to) {
            case ORDINARY -> 0;
            case FURY -> FURY_TICKS;
            case TIRED -> TIRED_TICKS;
        };
        furies = Math.max(furies, gone(health));
        fed = false;
    }

    private void rage() {
        mood = Mood.FURY;
        ticksLeft = FURY_TICKS;
    }

    /** It has eaten everything. */
    public void feast() {
        rage();
        fed = true;
    }

    /** Its hunters gave up and it has all its health again. */
    public void calm() {
        mood = Mood.ORDINARY;
        ticksLeft = furies = 0;
        feasted = fed = false;
    }

    /** To save it. */
    public int[] save() {
        return new int[] {mood.ordinal(), ticksLeft, furies, feasted ? 1 : 0, fed ? 1 : 0};
    }

    public void load(int[] saved) {
        if (saved.length == 5 && saved[0] >= 0 && saved[0] < Mood.values().length) {
            mood = Mood.values()[saved[0]];
            ticksLeft = saved[1];
            furies = saved[2];
            feasted = saved[3] != 0;
            fed = saved[4] != 0;
        }
    }
}
