package dev.traque.beast.rules;

import dev.traque.beast.rules.BeastMove.Zone;

import java.util.List;

/** The attacks of the sparring dummy, always in the same order so that hunters can learn them. */
public enum SparringMove {
    /** The heavy arm falls in front. Made for the guard. */
    SLAM(new BeastMove(44, 18, 24, 26, 6, false, new Zone(3.2, 2.5, 20, 0, 0))),
    /** The arms open and the whole body turns once. Made for the roll or the shoulder. */
    SPIN(new BeastMove(52, 24, 30, 35, 5, false, new Zone(3, 1.8, 15, -180, 180))),
    /** Both arms crash down, long announced. Made for the tackle or the roll. */
    CRUSH(new BeastMove(72, 32, 40, 42, 12, true, new Zone(3.6, 2.8, 35, 0, 0)));

    public static final List<SparringMove> PATTERN = List.of(SLAM, SLAM, SPIN, SLAM, CRUSH);
    /** Between two attacks. */
    public static final int REST_TICKS = 26;

    private final BeastMove move;

    SparringMove(BeastMove move) {
        this.move = move;
    }

    public BeastMove move() {
        return move;
    }

    /** The attack at this place of the pattern, which starts over at the end. */
    public static SparringMove at(int step) {
        return PATTERN.get(Math.floorMod(step, PATTERN.size()));
    }
}
