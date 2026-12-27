package dev.wyverncraft.armour.rules;

/** A hole for one {@link Jewel} of the same kind and of this tier or below. */
public record Socket(SkillFamily kind, int tier) {
    public static final int MOST_TIER = 3;

    public boolean accepts(Jewel jewel) {
        return jewel.kind() == kind && jewel.tier() <= tier;
    }
}
