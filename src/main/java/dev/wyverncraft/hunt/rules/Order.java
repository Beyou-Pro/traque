package dev.wyverncraft.hunt.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A contract that a party has taken, until its beast appears. The hunters do not change any more, except when one gives up. */
public final class Order {
    /** Nobody got there in this long: the contract goes back to the board. */
    public static final int TICKS = 60 * 60 * 20;
    /** The beast comes once a hunter is this close to the site. In blocks, flat distances. */
    public static final int NEAR = 112;
    /** Somebody this close for this long without any good place: the site changes. */
    public static final int CLOSE = 64, STUCK_TICKS = 20 * 20;
    /** How far a site is from who takes the contract: the search starts between the first two, and stops at the last one. */
    public static final int NEAREST = 160, NEAREST_AT_MOST = 400, FURTHEST = 1600;

    private static final double[] STRENGTH = {1, 1.55, 2, 2.4, 2.75, 3.1, 3.4, 3.7};

    private final UUID id;
    private final String contract;
    private Hunt.Place site;
    private final List<UUID> hunters;
    private int ticksLeft, stuckTicks;

    public Order(UUID id, String contract, Hunt.Place site, List<UUID> hunters, int ticksLeft) {
        this.id = id;
        this.contract = contract;
        this.site = site;
        this.hunters = new ArrayList<>(hunters);
        this.ticksLeft = ticksLeft;
    }

    /** How many times the health of an ordinary beast it has for this many hunters. Its blows stay the same. */
    public static double strength(int hunters) {
        return STRENGTH[Math.max(1, Math.min(STRENGTH.length, hunters)) - 1];
    }

    public UUID id() {
        return id;
    }

    public String contract() {
        return contract;
    }

    public Hunt.Place site() {
        return site;
    }

    public List<UUID> hunters() {
        return hunters;
    }

    public int ticksLeft() {
        return ticksLeft;
    }

    /** @return whether the time is over */
    public boolean wait(int ticks) {
        ticksLeft -= ticks;
        return ticksLeft <= 0;
    }

    /** @return whether it is time to look for another site */
    public boolean stuck(boolean close, int ticks) {
        stuckTicks = close ? stuckTicks + ticks : 0;
        return stuckTicks >= STUCK_TICKS;
    }

    public void move(Hunt.Place next) {
        site = next;
        stuckTicks = 0;
    }

    /** @return whether nobody is left */
    public boolean giveUp(UUID hunter) {
        hunters.remove(hunter);
        return hunters.isEmpty();
    }
}
