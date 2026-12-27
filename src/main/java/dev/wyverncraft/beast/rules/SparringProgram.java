package dev.wyverncraft.beast.rules;

import java.util.List;

import static dev.wyverncraft.beast.rules.SparringMove.*;

/** What the sparring dummy has been told to do. The order is the one hunters go through. */
public enum SparringProgram {
    /** Every attack, normal ones and the heavy one. */
    CYCLE(SLAM, SLAM, SPIN, SLAM, CRUSH),
    /** Never wakes up. */
    IDLE,
    /** Only attacks that the guard stops. */
    NORMAL(SLAM, SLAM, SPIN),
    HEAVY(CRUSH);

    private final List<SparringMove> moves;

    SparringProgram(SparringMove... moves) {
        this.moves = List.of(moves);
    }

    public List<SparringMove> moves() {
        return moves;
    }

    /** The attack at this step of the program, which starts over at the end. IDLE has none. */
    public SparringMove at(int step) {
        return moves.get(Math.floorMod(step, moves.size()));
    }

    public SparringProgram next() {
        return values()[(ordinal() + 1) % values().length];
    }
}
