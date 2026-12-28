package dev.wyverncraft.ailment.rules;

/**
 * What blows add up to on one creature, until it gives in for a while.
 *
 * @param value what the blows added, less what time took back
 * @param times how often it gave in: each time makes the next one harder
 * @param left  ticks left in that state, 0 outside of it
 */
public record Gauge(float value, int times, int left) {
    public static final Gauge EMPTY = new Gauge(0, 0, 0);

    /**
     * @param threshold of the first time
     * @param growth    factor of the threshold after each time
     * @param decay     what time takes back at each tick
     * @param ticks     how long it lasts
     */
    public record Limits(float threshold, float growth, float decay, int ticks) {}

    public boolean isActive() {
        return left > 0;
    }

    /** What it takes now. */
    public float threshold(Limits limits) {
        return limits.threshold * (float) Math.pow(limits.growth, times);
    }

    /** Blows add nothing while it lasts. */
    public Gauge add(float amount, Limits limits) {
        if (isActive() || amount <= 0) {
            return this;
        }
        return value + amount >= threshold(limits) ? new Gauge(0, times + 1, limits.ticks) : new Gauge(value + amount, times, 0);
    }

    public Gauge tick(Limits limits) {
        return isActive() ? new Gauge(value, times, left - 1) : value > 0 ? new Gauge(Math.max(0, value - limits.decay), times, 0) : this;
    }
}
