package com.example.huntaddon.beast;

import dev.wyverncraft.beast.rules.BeastAction;
import dev.wyverncraft.beast.rules.BeastMove;
import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.harm.rules.HarmProfile;

/** What a Cairnhorn does, for one of the ordinary size. */
public enum CairnhornMove implements BeastAction {
    /** The horn goes up in front. Made for the guard. */
    BUTT(new BeastMove(30, 8, 12, 14, 25, HarmProfile.blow(20), false, new Zone(3.4, 2.5, 35, 0, 0))),
    /** Straight on, from far away. Heavy, made for the roll. */
    CHARGE(new BeastMove(60, 20, 22, 36, 45, HarmProfile.blow(50), true, new Zone(2.6, 2.5, 70, 0, 0))),
    /** Its horn has just broken. */
    DAZED(BeastMove.harmless(60));

    private final BeastMove move;

    CairnhornMove(BeastMove move) {
        this.move = move;
    }

    @Override
    public BeastMove move() {
        return move;
    }
}
