package dev.wyverncraft.hunt.rules;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** What each party has taken off a free beast. The first one to reach {@link #SHARE} of its health reserves it. */
public final class Engagement {
    /** Of the whole health of the beast. */
    public static final float SHARE = 0.05f;
    /** Ticks without a blow after which a beast that hunts nobody forgets who had hurt it. */
    public static final int FORGOTTEN_TICKS = 60 * 20;

    private static final float ROUNDING = 1e-3f;

    private record Score(Set<UUID> members, float taken) {}

    private final Map<UUID, Score> scores = new HashMap<>();
    private long lastBlow;

    /**
     * Counts one blow. A party that is no longer made of the same hunters starts again from this one.
     *
     * @param taken what it really took off
     * @return whether this party now reserves the beast
     */
    public boolean hit(Party party, float taken, float wholeHealth, long now) {
        lastBlow = now;
        Set<UUID> members = Set.copyOf(party.members());
        Score score = scores.merge(party.id(), new Score(members, taken),
                (before, blow) -> before.members().equals(members) ? new Score(members, before.taken() + taken) : blow);
        return score.taken() >= wholeHealth * SHARE - ROUNDING;
    }

    public float taken(UUID party) {
        Score score = scores.get(party);
        return score == null ? 0 : score.taken();
    }

    /** To call from time to time while the beast hunts nobody. */
    public void forget(long now) {
        if (now - lastBlow >= FORGOTTEN_TICKS) {
            clear();
        }
    }

    public void clear() {
        scores.clear();
    }
}
