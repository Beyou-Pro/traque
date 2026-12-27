package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.harm.rules.HarmProfile;

/** The attacks of the sparring dummy. {@link SparringProgram} gives their order. */
public enum SparringMove {
    /** The heavy arm falls in front. Made for the guard. */
    SLAM(new BeastMove(44, 18, 24, 26, 30, HarmProfile.blow(20), false, new Zone(3.2, 2.5, 20, 0, 0))),
    /** The arms open and the whole body turns once. Made for the roll or the shoulder. */
    SPIN(new BeastMove(52, 24, 30, 35, 25, HarmProfile.blow(35), false, new Zone(3, 1.8, 15, -180, 180))),
    /** Both arms crash down, long announced. Made for the tackle or the roll. */
    CRUSH(new BeastMove(72, 32, 40, 42, 60, HarmProfile.blow(60), true, new Zone(3.6, 2.8, 35, 0, 0)));

    /** Between two attacks. */
    public static final int REST_TICKS = 26;

    private final BeastMove move;

    SparringMove(BeastMove move) {
        this.move = move;
    }

    public BeastMove move() {
        return move;
    }
}
