package dev.wyverncraft.harm.rules;

import java.util.List;
import java.util.stream.Stream;

/**
 * The claws that touched one hunter a moment ago, and how long they have been still to close their wounds.
 *
 * @param hits  times of the world
 * @param still ticks spent crouching without moving
 */
public record Wounds(List<Long> hits, int still) {
    public static final Wounds NONE = new Wounds(List.of(), 0);
    /** So many blows in this many ticks open a wound. */
    public static final int WITHIN = 10 * 20, ORDINARY = 3, IN_FURY = 2;
    public static final int BLEEDS = 12 * 20;
    /** Health lost each second out of 100, twice as much for whoever runs or attacks. */
    public static final float LOSS = 1.5f;
    public static final int CLOSES = 4 * 20;

    public Wounds hit(long now) {
        return new Wounds(Stream.concat(hits.stream().filter(hit -> now - hit < WITHIN), Stream.of(now)).toList(), 0);
    }

    /** @param broken forelegs whose claws are gone */
    public boolean opens(boolean fury, int broken) {
        return hits.size() >= (fury ? IN_FURY : ORDINARY) + broken;
    }

    public Wounds rest(boolean resting) {
        return resting ? new Wounds(hits, still + 1) : still == 0 ? this : new Wounds(hits, 0);
    }

    public boolean closes() {
        return still >= CLOSES;
    }

    public static float loss(boolean effort) {
        return effort ? 2 * LOSS : LOSS;
    }
}
