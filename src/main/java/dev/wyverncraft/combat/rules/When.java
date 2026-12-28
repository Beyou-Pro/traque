package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;
import org.jetbrains.annotations.Nullable;

/**
 * When a move can follow. Null, or 0, asks for nothing.
 *
 * @param level   least level of the charge
 * @param landed  whether the attack before it hurt somebody
 * @param fresh   whether the weapon has just been drawn
 * @param power   whether the hunter carries the {@link Moveset.Power}
 * @param from    first tick of the attack before it
 * @param to      last tick of the attack before it
 */
@AddonApi
public record When(int level, @Nullable Footing footing, @Nullable Boolean landed, @Nullable Boolean fresh, @Nullable Boolean power, int from, int to) {
    public static final When ALWAYS = new When(0, null, null, null, null, 0, Integer.MAX_VALUE);

    public static When footing(Footing footing) {
        return new When(0, footing, null, null, null, 0, Integer.MAX_VALUE);
    }

    public static When landed(boolean landed) {
        return new When(0, null, landed, null, null, 0, Integer.MAX_VALUE);
    }

    boolean suits(CombatState state, int reached, Footing standing) {
        return reached >= level && (footing == null || footing == standing) && (landed == null || landed == state.landed())
                && (fresh == null || fresh == CombatRules.isFresh(state)) && (power == null || power == state.power())
                && state.ticks() >= from && state.ticks() <= to;
    }
}
