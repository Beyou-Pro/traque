package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;

/**
 * What a species does between two attacks. Its body no longer follows the hunter meanwhile: this is when its flanks and its tail are open.
 * An enum for each species is enough.
 */
@AddonApi
public interface BeastThought {
    /** How long it waits when it goes straight on to the next attack, without any thought. */
    int CHAIN_TICKS = 12;

    /** Whether its head follows the hunter. */
    default boolean isWatching() {
        return true;
    }

    /** Slow steps without turning: 1 to its right, -1 to its left, 0 to stand still. */
    default float sidestep() {
        return 0;
    }

    /** This thought, for that long. */
    @AddonApi
    record Pause<T>(T thought, int ticks) {}
}
