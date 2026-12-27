package dev.wyverncraft.beast.rules;

/**
 * A part of a creature that a hunter can choose to aim at, and its place on the wheel where it is chosen.
 *
 * @param name  same as its text {@code beast_part.wyverncraft.<name>}
 * @param angle degrees from the top of the wheel, clockwise, or {@link #CENTRE}
 * @param fate  what enough damage does to it
 */
public record WheelPart(String name, BodyPart kind, float angle, Fate fate) {
    /** In the middle of the wheel. At most one part of a creature is there. */
    public static final float CENTRE = -1;

    public enum Fate {
        NONE, BREAKS, SEVERED
    }
}
