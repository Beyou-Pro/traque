package dev.wyverncraft.hunt.rules;

/**
 * What a hunter has won against one species.
 *
 * @param tallest height of the greatest one, in blocks, or 0 when nobody measured it
 */
public record Tally(int hunts, float tallest) {
    public static final Tally NONE = new Tally(0, 0);
    /** Hunted before anything was counted: at least once. */
    public static final Tally UNCOUNTED = new Tally(1, 0);

    /** With one more of this height. */
    public Tally with(float height) {
        return new Tally(hunts + 1, Math.max(tallest, height));
    }
}
