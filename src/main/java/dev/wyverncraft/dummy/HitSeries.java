package dev.wyverncraft.dummy;

import java.util.Locale;

/** Hits taken without a long pause between them. Times are in ticks. */
public final class HitSeries {
    static final int PAUSE_TICKS = 60;

    private double total;
    private int hits;
    private int first, last;

    void add(float damage, int now) {
        if (hits == 0) {
            first = now;
        }
        last = now;
        total += damage;
        hits++;
    }

    boolean isOver(int now) {
        return hits > 0 && now - last >= PAUSE_TICKS;
    }

    public double total() {
        return total;
    }

    public int hits() {
        return hits;
    }

    /** From the first hit to the last one, counted as at least one second so that a single hit makes sense. */
    double perSecond() {
        return total / Math.max(1, (last - first) / 20.0);
    }

    /** At most one decimal, and a short form for absurd values. */
    public static String format(double damage) {
        if (damage >= 1_000_000) {
            return String.format(Locale.ROOT, "%.1e", damage);
        }
        String text = String.format(Locale.ROOT, "%.1f", damage);
        return text.endsWith(".0") ? text.substring(0, text.length() - 2) : text;
    }
}
