package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * What the Corvalith does in a fight. Distances are those of one of the {@link CorvalithSize#ORDINARY} height, and grow with it.
 * The order is the one sent to clients: add at the end.
 */
public enum CorvalithMove {
    /** One leg strikes in front. Short, made for the guard. */
    KICK(new BeastMove(26, 7, 11, 13, 30, HarmProfile.blow(20), false, new Zone(4.6, 3, 28, 0, 0))),
    /** The whole body turns once and the crystals mow everything around. Made for the roll. */
    SWEEP(new BeastMove(44, 16, 20, 28, 35, HarmProfile.blow(35), false, new Zone(5.4, 2.4, 18, 180, -180))),
    /** Thrown forward by its tail, from far away, and crashes where its target was. Heavy, made for the roll or the tackle. */
    POUNCE(new BeastMove(62, 20, 24, 37, 55, HarmProfile.blow(60), true, new Zone(3.1, 3, 180, 0, 0))),
    /** The crystals hit the ground and others burst out of it, in front. Partly of the void. */
    SHARDS(new BeastMove(66, 28, 36, 40, 40, HarmProfile.blow(40).with(Element.VOID, 0.375f), false, new Zone(9, 2, 20, 0, 0))),
    /** The sweep, once the crystals are gone: shorter and weaker. */
    STUMP_SWEEP(new BeastMove(44, 16, 20, 28, 15, HarmProfile.blow(15), false, new Zone(3.9, 2.4, 18, 180, -180))),
    /** Its tail or its crest has just broken. Hurts nobody. */
    STAGGER(new BeastMove(70, 0, 1, 0, 0, HarmProfile.blow(0), false, new Zone(0, 0, 0, 0, 0))),
    /** One of its legs has just broken: it falls on its side and struggles before it gets up. Hurts nobody. */
    TOPPLE(new BeastMove(100, 0, 1, 0, 0, HarmProfile.blow(0), false, new Zone(0, 0, 0, 0, 0)));

    /** The tail pushes at this tick of the pounce, and this many ticks carry the beast forward. */
    public static final int LEAP_TICK = 20, LEAP_TICKS = 15;
    /** Up, once, in blocks per tick: back on flat ground when {@link #POUNCE} stops hurting. */
    public static final double LEAP_UP = 0.62;
    public static final double LEAP_MOST = 13;
    /** It comes down this far from the middle of its target. */
    private static final double LANDS_BEFORE = 1.5;
    /** Past this angle its target is not in front any more, and only the sweep reaches it. */
    private static final double IN_FRONT = 60;

    private final BeastMove move;

    CorvalithMove(BeastMove move) {
        this.move = move;
    }

    public BeastMove move() {
        return move;
    }

    public boolean isSweep() {
        return this == SWEEP || this == STUMP_SWEEP;
    }

    /** It has to catch its breath afterwards. */
    public boolean isGreat() {
        return this == POUNCE || this == SHARDS;
    }

    /** It did not choose this one. */
    public boolean isFall() {
        return this == STAGGER || this == TOPPLE;
    }

    /** How far the body has turned, in degrees, positive to the left. The tail is where the zone is. */
    public double turn(double ticks) {
        return isSweep() && ticks >= move.hitsFrom() && ticks <= move.hitsTo() + 1 ? move.angle(ticks) - 180 : 0;
    }

    /** Whether the attack makes sense against a target there. */
    private boolean suits(double distance, double angle, boolean tailBroken, boolean turnsFirst) {
        double away = Math.abs(angle);
        boolean swept = away <= IN_FRONT || !turnsFirst;
        return switch (this) {
            case KICK -> distance <= 4.3 && away <= 35;
            case SWEEP -> !tailBroken && distance <= 5.2 && swept;
            case STUMP_SWEEP -> tailBroken && distance <= 3.7 && swept;
            case POUNCE -> !tailBroken && distance >= 5.5 && distance <= LEAP_MOST && away <= 20;
            case SHARDS -> !tailBroken && distance >= 3.5 && distance <= 8.5 && away <= 20;
            case STAGGER, TOPPLE -> false;
        };
    }

    /**
     * The next attack, or null when it has to turn or to come closer first. It never does the same thing twice while it has a choice.
     *
     * @param distance   on the ground, in blocks of an ordinary one
     * @param angle      direction of the target, 0 in front
     * @param turnsFirst it would rather turn towards somebody behind it than sweep at once
     * @param roll       random, from 0 to 1 excluded
     */
    @Nullable
    public static CorvalithMove choose(double distance, double angle, boolean tailBroken, @Nullable CorvalithMove last, boolean turnsFirst,
                                       double roll) {
        List<CorvalithMove> suitable = Arrays.stream(values()).filter(move -> move.suits(distance, angle, tailBroken, turnsFirst)).toList();
        List<CorvalithMove> fresh = suitable.stream().filter(move -> move != last).toList();
        List<CorvalithMove> choice = fresh.isEmpty() ? suitable : fresh;
        return choice.isEmpty() ? null : choice.get((int) (roll * choice.size()));
    }

    /** How much of the leap is done in one tick, to land just before a target at this distance. */
    public static double leapStep(double distance) {
        return Math.clamp(distance - LANDS_BEFORE, 0, LEAP_MOST) / LEAP_TICKS;
    }
}
