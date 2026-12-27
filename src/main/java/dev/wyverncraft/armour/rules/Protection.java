package dev.wyverncraft.armour.rules;

import dev.wyverncraft.harm.rules.HarmProfile;

import java.util.Set;

/** What the guard and the armour let through. The only place where the formula is written. */
public final class Protection {
    /** The defence that halves a blow. Twice as much leaves a third of it, three times a quarter: never nothing. */
    public static final int HALVING_DEFENCE = 80;
    /** Resistance above this is lost, so that no element ever becomes harmless. A weakness at most doubles the damage. */
    public static final int MOST_RESISTANCE = 75, LEAST_RESISTANCE = -100;

    private Protection() {}

    /** Part of a blow that goes through this defence, from 1 down. */
    public static float defence(float defence) {
        return HALVING_DEFENCE / (HALVING_DEFENCE + Math.max(0, defence));
    }

    /** Part of the damage of an element that goes through this resistance, above 1 when it is negative. */
    public static float resistance(float resistance) {
        return 1 - Math.clamp(resistance, LEAST_RESISTANCE, MOST_RESISTANCE) / 100f;
    }

    /**
     * Health taken from a player, before absorption. Not rounded.
     *
     * @param amount of damage, on the scale of the profile
     * @param guard  part of the blow that goes through the guard, 1 without one
     * @param active what the skills of this player wait for and that is true now
     */
    public static float taken(float amount, HarmProfile harm, float guard, Worn worn, Set<Condition> active) {
        float reduced = harm.physical() * defence(worn.defence(active));
        for (var element : harm.elements().entrySet()) {
            reduced += element.getValue() * resistance(worn.resistance(element.getKey()));
        }
        return amount * harm.scale() * (reduced * guard + harm.fixed() * (harm.fixedBlockable() ? guard : 1));
    }

    /** Defence of a piece of armour that only has the numbers of the game. */
    public static int vanillaDefence(double armour, double toughness) {
        return Math.max(0, (int) Math.round(2 * armour + toughness));
    }
}
