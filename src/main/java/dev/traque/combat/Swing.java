package dev.traque.combat;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/**
 * One attack of a player.
 *
 * @param yaw     direction of the body, locked for the whole swing
 * @param touched ids of the entities this swing already reached; only the server fills it
 */
public record Swing(float yaw, IntSet touched) {
    public Swing(float yaw) {
        this(yaw, new IntOpenHashSet());
    }
}
