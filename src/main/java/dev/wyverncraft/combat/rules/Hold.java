package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;

/**
 * How a charge builds up, in ticks. {@link Handling#chargeTime} makes the levels come sooner, never the rest.
 *
 * @param perLevel    from one level to the next
 * @param levels      the highest level
 * @param best        held longer than this once the highest level is reached, the charge drops back by one
 * @param released    held this long, the attack starts by itself
 */
@AddonApi
public record Hold(int perLevel, int levels, int best, int released) {
    public Hold {
        if (perLevel < 1 || levels < 1 || best < 0 || released <= perLevel * levels) {
            throw new IllegalArgumentException("A charge of " + levels + " levels of " + perLevel + " ticks cannot leave by itself after " + released);
        }
    }

    /** Charge level after this long, from 0. */
    int level(int ticks, float chargeTime) {
        if (ticks > reachedAt(levels, chargeTime) + best) {
            return levels - 1;
        }
        int level = 0;
        while (level < levels && ticks >= reachedAt(level + 1, chargeTime)) {
            level++;
        }
        return level;
    }

    private int reachedAt(int level, float chargeTime) {
        return (int) Math.ceil(level * perLevel * chargeTime - 1e-3);
    }
}
