package dev.wyverncraft.armour.rules;

import java.util.List;

/**
 * How far a piece can be made stronger.
 *
 * @param defence what each level adds
 * @param points  of material to reach each level, counted from the new piece
 */
public record Reinforcement(int defence, List<Integer> points) {
    public Reinforcement {
        points = List.copyOf(points);
    }

    public int highest() {
        return points.size();
    }

    /** What has been done to one piece. The credit is the material that was not needed yet. */
    public record State(int level, int credit) {
        public static final State NEW = new State(0, 0);
    }

    /** The same state, within what this piece allows: anybody can write anything on an item. */
    public State clamp(State state) {
        int level = Math.clamp(state.level(), 0, highest());
        return new State(level, Math.clamp(state.credit(), 0, points.getLast() - reached(level)));
    }

    private int reached(int level) {
        return level == 0 ? 0 : points.get(level - 1);
    }

    /** Points to pay for the next level, 0 at the highest. */
    public int missing(State state) {
        return state.level() >= highest() ? 0 : Math.max(0, points.get(state.level()) - reached(state.level()) - state.credit());
    }

    /** One level more, for this many points. What is too much is kept, as far as another level can use it. */
    public State raise(State state, int paid) {
        int over = state.credit() + paid - (points.get(state.level()) - reached(state.level()));
        return clamp(new State(state.level() + 1, over));
    }
}
