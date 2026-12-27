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

    public GuardReaction against(float impact) {
        return impact <= weak ? GuardReaction.WEAK : impact <= medium ? GuardReaction.MEDIUM : GuardReaction.STRONG;
    }
}
