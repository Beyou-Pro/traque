package dev.wyverncraft.combat.rules;

/**
 * What a hunter can still spend.
 *
 * @param current what is left, from 0 to {@code cap}
 * @param cap     how far it can refill. Hunting wears it down, from {@code nominal} to {@link #FLOOR}.
 * @param nominal the highest cap: {@link #BASE}, or {@link #MEAL} after a meal
 * @param pause   ticks left before it refills
 */
public record Stamina(float current, float cap, float nominal, int pause) {
    public static final float BASE = 100, MEAL = 150, FLOOR = 25;
    /** What hunting takes from the cap each time, and what a ration gives back. */
    public static final float STEP = 25;
    public static final int PAUSE_TICKS = 20;
    public static final float REFILL_PER_TICK = 1.25f;
    public static final Stamina FULL = new Stamina(BASE);

    public Stamina {
        // Also what makes any saved value safe to read.
        nominal = nominal >= MEAL ? MEAL : BASE;
        cap = clamp(cap, FLOOR, nominal);
        current = clamp(current, 0, cap);
        pause = Math.clamp(pause, 0, PAUSE_TICKS);
    }

    /** Rested, without a meal. */
    public Stamina(float current) {
        this(current, BASE, BASE, 0);
    }

    /** What is not a number counts for the least. */
    private static float clamp(float value, float least, float most) {
        return value >= least ? Math.min(value, most) : least;
    }

    public boolean isFull() {
        return current >= cap && pause == 0;
    }

    public Stamina spend(float cost) {
        return cost > 0 ? new Stamina(current - cost, cap, nominal, PAUSE_TICKS) : this;
    }

    /**
     * @param held   whether what the hunter does keeps it from refilling
     * @param refill factor of what comes back
     */
    Stamina tick(boolean held, float refill) {
        if (pause > 0) {
            return new Stamina(current, cap, nominal, pause - 1);
        }
        return held || current >= cap ? this : new Stamina(current + REFILL_PER_TICK * refill, cap, nominal, 0);
    }

    /** Some of it at once. The pause goes on. */
    public Stamina restore(float amount) {
        return new Stamina(current + amount, cap, nominal, pause);
    }

    /** A long hunt. */
    public Stamina tire() {
        return new Stamina(current, cap - STEP, nominal, pause);
    }

    /** Gives back one step of what the hunt took. */
    public Stamina ration() {
        return new Stamina(current + STEP, cap + STEP, nominal, pause);
    }

    public Stamina meal() {
        return new Stamina(MEAL, MEAL, MEAL, 0);
    }

    public Stamina mealOver() {
        return new Stamina(current, cap, BASE, pause);
    }
}
