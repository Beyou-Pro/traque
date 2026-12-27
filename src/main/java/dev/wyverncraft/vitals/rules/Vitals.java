package dev.wyverncraft.vitals.rules;

/**
 * What the game does not know about the health of a hunter. The health itself stays in the entity.
 *
 * @param mealTicks    left before the meal is over, 0 without one
 * @param huntedTicks  spent hunting since the stamina last wore down
 * @param engagedTicks left before a hunter that no beast looks at any more is out of the hunt
 */
public record Vitals(RedHealth red, int mealTicks, int huntedTicks, int engagedTicks) {
    public static final Vitals RESTED = new Vitals(RedHealth.NONE, 0, 0, 0);
    /** Maximum health without a meal, and what a meal adds to it. */
    public static final float BASE_HEALTH = 100, MEAL_HEALTH = 50;
    /** Hunting that takes one step from the cap of the stamina. */
    public static final int WEAR_TICKS = 6000;
    private static final int ENGAGED_TICKS = 200;

    public Vitals withRed(RedHealth red) {
        return new Vitals(red, mealTicks, huntedTicks, engagedTicks);
    }

    /** Another meal lasts at least as long as what was left of the last one. */
    public Vitals withMeal(int ticks) {
        return new Vitals(red, Math.max(mealTicks, ticks), huntedTicks, engagedTicks);
    }

    /** A beast is after this hunter. */
    public Vitals engage() {
        return new Vitals(red, mealTicks, huntedTicks, ENGAGED_TICKS);
    }

    /**
     * The clocks one tick later. Out of the hunt, the one of the hunt waits.
     *
     * @param speed of the red health, see {@link RedHealth#healed}
     * @param wear  pace at which hunting wears the stamina, 1 without any skill. At 0 it does not count.
     */
    public Vitals tick(float speed, float wear) {
        boolean hunting = engagedTicks > 0 && wear > 0;
        return new Vitals(red.tick(speed), Math.max(0, mealTicks - 1), isWearing(wear) ? 0 : hunting ? huntedTicks + 1 : huntedTicks,
                Math.max(0, engagedTicks - 1));
    }

    /** Whether this tick of the hunt is the one that wears the stamina. To read before {@link #tick}. */
    public boolean isWearing(float wear) {
        return engagedTicks > 0 && wear > 0 && huntedTicks + 1 >= Math.round(WEAR_TICKS / wear);
    }
}
