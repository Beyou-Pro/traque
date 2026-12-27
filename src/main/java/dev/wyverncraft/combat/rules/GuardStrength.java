package dev.wyverncraft.combat.rules;

/**
 * How well a weapon guards.
 *
 * @param weak   the strongest impact that it takes with a weak reaction
 * @param medium the same with a medium one. Anything above is strong.
 */
public record GuardStrength(float weak, float medium) {
    /** For a weapon that says nothing about itself. */
    public static final GuardStrength ORDINARY = new GuardStrength(25, 50);

    /** The same weapon held by somebody who guards better. */
    public GuardStrength with(float points) {
        return new GuardStrength(weak + points, medium + points);
    }

    public GuardReaction against(float impact) {
        return impact <= weak ? GuardReaction.WEAK : impact <= medium ? GuardReaction.MEDIUM : GuardReaction.STRONG;
    }
}
