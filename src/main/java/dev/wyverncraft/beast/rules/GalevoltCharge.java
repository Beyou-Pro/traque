package dev.wyverncraft.beast.rules;

/** The lightning that one Galevolt holds, from 0 to {@link #MOST}. What it holds decides how it shines, how hard it strikes and what it dares. */
public final class GalevoltCharge {
    public enum Level {
        /** Nothing is seen. */
        NORMAL,
        /** Small arcs. It can throw its beam. */
        CHARGING,
        /** Every attack hurts more. */
        CHARGED,
        /** It holds all that it can: its organs are out, and the greatest of its attacks is ready. */
        OVERCHARGED,
        /** It has just given everything: nothing charges it for a while. */
        DISCHARGED
    }

    public static final int MOST = 100;
    /** What each broken part takes from the most it can hold, and from what it holds at that moment. */
    public static final int PART_HOLDS = 10, PART_LOSES = 20;
    /** Each tick: in a fight, under a thunderstorm, and while its wings or its tail drag over sand. */
    public static final double FIGHT = 0.02, STORM = 0.05, SAND = 0.04;
    /** At once: the attack of this kind that ends on sand. */
    public static final double SAND_BLOW = 4;
    public static final int DISCHARGED_TICKS = 10 * 20;

    /** From what it holds, it is charging, then charged. */
    public record Thresholds(int charging, int charged) {
        public static final Thresholds ORDINARY = new Thresholds(25, 60);
    }

    private double held;
    private int broken, empty;

    public double held() {
        return held;
    }

    /** The most that it can hold now. */
    public int capacity() {
        return MOST - broken * PART_HOLDS;
    }

    public Level level(Thresholds thresholds) {
        if (empty > 0) {
            return Level.DISCHARGED;
        }
        if (held >= capacity()) {
            return Level.OVERCHARGED;
        }
        return held >= thresholds.charged ? Level.CHARGED : held >= thresholds.charging ? Level.CHARGING : Level.NORMAL;
    }

    /** One more tick after its great discharge. */
    public void tick() {
        empty = Math.max(0, empty - 1);
    }

    /** A Galevolt that is hurt holds less, and gathers it as much more slowly: breaking it never brings its great discharge sooner. */
    public void gain(double amount) {
        if (empty == 0) {
            hold(held + amount * capacity() / MOST);
        }
    }

    public void lose(double amount) {
        hold(held - amount);
    }

    /** Whatever it did before. */
    public void hold(double amount) {
        held = Math.clamp(amount, 0, capacity());
    }

    /** How many of its parts are broken. */
    public void broken(int parts) {
        broken = parts;
        hold(held);
    }

    /** Everything leaves at once. */
    public void discharge() {
        held = 0;
        empty = DISCHARGED_TICKS;
    }

    /** Its hunters gave up. */
    public void calm() {
        held = empty = 0;
    }

    /** What a blow of the lightning attack does. */
    public static double gainOf(GalevoltMove move) {
        return switch (move) {
            case BEAM -> 12;
            case DISCHARGE, AIR_BEAM -> 10;
            case PIN -> 8;
            default -> 0;
        };
    }
}
