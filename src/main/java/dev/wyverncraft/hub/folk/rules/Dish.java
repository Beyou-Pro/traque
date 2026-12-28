package dev.wyverncraft.hub.folk.rules;

/** What the cook makes, from the cheapest. Sent by its position: add new ones at the end. */
public enum Dish {
    FISH_SOUP(1), CAMP_MEAL(2), HEARTY_MEAL(3);

    /** How long the fish soup lasts. The two other meals can be made without the cook, and have theirs with their item. */
    public static final int SOUP_MINUTES = 30;

    /** In emeralds. */
    public final int price;

    Dish(int price) {
        this.price = price;
    }
}
