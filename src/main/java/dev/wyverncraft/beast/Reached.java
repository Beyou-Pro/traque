package dev.wyverncraft.beast;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.ints.IntSet;

/**
 * The players that one attack of a creature already dealt with, by id.
 *
 * @param hurt    it hits each of them once
 * @param avoided they rolled through it, which counts once. It can still hurt them later.
 */
public record Reached(IntSet hurt, IntSet avoided) {
    public Reached() {
        this(new IntOpenHashSet(), new IntOpenHashSet());
    }

    /** For another attack. */
    public void clear() {
        hurt.clear();
        avoided.clear();
    }
}
