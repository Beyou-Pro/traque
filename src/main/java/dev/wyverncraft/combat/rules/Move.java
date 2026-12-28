package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;

/**
 * The timings of an attack, in ticks from 0.
 *
 * @param ticks      how long it lasts
 * @param hitsFrom   first tick that hurts
 * @param hitsTo     last tick that hurts
 * @param cancelFrom from this tick, another action can cut it short
 */
@AddonApi
public record Move(int ticks, int hitsFrom, int hitsTo, int cancelFrom) {
    public Move {
        if (hitsFrom < 1 || hitsFrom >= hitsTo || hitsTo >= ticks || cancelFrom > ticks) {
            throw new IllegalArgumentException("Not in order: an attack of " + ticks + " ticks that hurts from " + hitsFrom + " to " + hitsTo
                    + " and can be followed from " + cancelFrom);
        }
    }
}
