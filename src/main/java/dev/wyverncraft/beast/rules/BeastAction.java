package dev.wyverncraft.beast.rules;

import dev.wyverncraft.api.AddonApi;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** One thing that a species does in a fight. An enum for each species is enough. */
@AddonApi
public interface BeastAction {
    /** Its numbers, for a beast of the ordinary size. */
    BeastMove move();

    /** Every blow of it that the same hunter can take, for a beast of the ordinary size. None when it hurts nobody. */
    default List<BeastMove> strikes() {
        return move().damage() > 0 ? List.of(move()) : List.of();
    }

    /** How far the whole body has turned at this tick, in degrees, positive to the left. */
    default double turn(double ticks) {
        return 0;
    }

    /**
     * One of these, never the same twice while there is a choice. Null when there is none.
     *
     * @param last the one before
     * @param roll random, from 0 to 1 excluded
     */
    @Nullable
    static <M> M choose(List<M> suitable, @Nullable M last, double roll) {
        List<M> fresh = suitable.stream().filter(move -> move != last).toList();
        List<M> choice = fresh.isEmpty() ? suitable : fresh;
        return choice.isEmpty() ? null : choice.get((int) (roll * choice.size()));
    }
}
