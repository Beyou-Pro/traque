package dev.wyverncraft.hub.folk.rules;

/**
 * A dish that was paid for and is not served yet.
 *
 * @param ticks left before it is ready
 */
public record Order(Dish dish, int ticks) {
    public static final int COOKING_TICKS = 60;

    public enum Answer {
        ACCEPTED, ALREADY_ORDERED, COOK_BUSY, TOO_POOR
    }

    public static Order of(Dish dish) {
        return new Order(dish, COOKING_TICKS);
    }

    /**
     * @param waiting  whether this hunter already waits for a dish, from any cook
     * @param busy     whether this cook already works
     * @param emeralds that the hunter has
     */
    public static Answer answer(Dish dish, boolean waiting, boolean busy, int emeralds) {
        return waiting ? Answer.ALREADY_ORDERED : busy ? Answer.COOK_BUSY : emeralds < dish.price ? Answer.TOO_POOR : Answer.ACCEPTED;
    }

    public Order tick() {
        return new Order(dish, ticks - 1);
    }

    public boolean isReady() {
        return ticks <= 0;
    }
}
