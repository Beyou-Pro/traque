package dev.traque.combat;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/**
 * One attack, or one guard, of a player.
 *
 * @param yaw     direction of the body, locked for the whole swing
 * @param touched ids of the entities this swing already reached; only the server fills it
 * @param blockedAt while guarding, tick of the last blow the guard paid for; only the server fills it
 * @param blocked   strength of that blow, 0 before the first one
 */
public record Swing(float yaw, IntSet touched, int blockedAt, float blocked) {
    public Swing(float yaw) {
        this(yaw, new IntOpenHashSet(), 0, 0);
    }

    Swing withBlock(int ticks, float damage) {
        return new Swing(yaw, touched, ticks, damage);
    }
}
