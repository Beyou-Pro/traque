package dev.wyverncraft.client.rules;

/** Movements that look the same at 30 and at 200 frames a second. */
public final class Ease {
    private Ease() {}

    /** @param halfLife seconds after which half of the way is done */
    public static double towards(double from, double to, double halfLife, double seconds) {
        return to + (from - to) * Math.pow(0.5, seconds / halfLife);
    }

    /** The same, but it does arrive. */
    public static double towards(double from, double to, double halfLife, double seconds, double close) {
        double next = towards(from, to, halfLife, seconds);
        return Math.abs(next - to) < close ? to : next;
    }

    /** What to add now to reduce this gap, no faster than {@code fastest} each second. */
    public static double step(double gap, double halfLife, double fastest, double seconds) {
        double step = gap - towards(gap, 0, halfLife, seconds), most = fastest * seconds;
        return Math.clamp(step, -most, most);
    }
}
