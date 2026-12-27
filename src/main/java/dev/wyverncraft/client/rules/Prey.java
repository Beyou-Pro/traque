package dev.wyverncraft.client.rules;

import java.util.Comparator;
import java.util.List;

/**
 * A creature that the wheel could be about.
 *
 * @param distance in blocks, from the hunter to its closest part
 * @param inView   on the screen, and not behind a wall
 * @param aimed    whether the hunter already aims at one of its parts
 */
public record Prey(int id, double distance, boolean inView, boolean aimed) {
    /** Blocks. */
    public static final double WITHIN = 24;
    /** The one already aimed at only gives way to one that is much closer. */
    private static final double KEPT = 3;

    /** The one the hunter means, or null: what is seen first, then the closest, and rather the same one as before. */
    public static Prey choose(List<Prey> around) {
        return around.stream().filter(prey -> prey.aimed || prey.distance <= WITHIN)
                .min(Comparator.comparing((Prey prey) -> !prey.inView).thenComparing(prey -> prey.aimed ? prey.distance / KEPT : prey.distance))
                .orElse(null);
    }
}
