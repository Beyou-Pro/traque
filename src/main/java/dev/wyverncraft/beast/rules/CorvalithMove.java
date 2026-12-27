package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/** What the Corvalith does in a fight. The order is the one sent to clients: add at the end. */
public enum CorvalithMove {
    /** One leg strikes in front. Short, made for the guard. */
    KICK(new BeastMove(26, 7, 11, 13, 30, HarmProfile.blow(20), false, new Zone(3.6, 3, 28, 0, 0))),
    /** The whole body turns once and the crystals mow everything around. Made for the roll. */
    SWEEP(new BeastMove(44, 16, 20, 28, 35, HarmProfile.blow(35), false, new Zone(4.2, 1.9, 18, 180, -180))),
    /** Thrown forward by its tail, from far away, and crashes where its target was. Heavy, made for the roll or the tackle. */
    POUNCE(new BeastMove(62, 20, 24, 37, 55, HarmProfile.blow(60), true, new Zone(2.3, 2.6, 180, 0, 0))),
    /** The crystals hit the ground and others burst out of it, in front. Partly of the void. */
    SHARDS(new BeastMove(66, 28, 36, 40, 40, HarmProfile.blow(40).with(Element.VOID, 0.375f), false, new Zone(7, 2, 20, 0, 0))),
    /** The sweep, once the crystals are gone: shorter and weaker. */
    STUMP_SWEEP(new BeastMove(44, 16, 20, 28, 15, HarmProfile.blow(15), false, new Zone(3.2, 1.9, 18, 180, -180))),
    /** Its tail has just broken. Hurts nobody. */
    STAGGER(new BeastMove(70, 0, 1, 0, 0, HarmProfile.blow(0), false, new Zone(0, 0, 0, 0, 0)));

    /** Between two attacks. It limps for longer without its tail. */
    public static final int REST_TICKS = 18, REST_TICKS_BROKEN = 34;
    /** The tail pushes at this tick of the pounce, and this many ticks carry the beast forward. */
    public static final int LEAP_TICK = 20, LEAP_TICKS = 15;
    /** Up, once, in blocks per tick: back on flat ground when {@link #POUNCE} stops hurting. */
    public static final double LEAP_UP = 0.62;
    public static final double LEAP_MOST = 11;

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

    /** How far the body has turned, in degrees, positive to the left. The tail is where the zone is. */
    public double turn(double ticks) {
        return isSweep() && ticks >= move.hitsFrom() && ticks <= move.hitsTo() + 1 ? move.angle(ticks) - 180 : 0;
    }

    /** Whether the attack makes sense against a target there. */
    private boolean suits(double distance, double angle, boolean tailBroken) {
        return switch (this) {
            case KICK -> distance <= 3.4 && Math.abs(angle) <= 50;
            case SWEEP -> !tailBroken && distance <= 4;
            case STUMP_SWEEP -> tailBroken && distance <= 3;
            case POUNCE -> !tailBroken && distance >= 4.5 && distance <= LEAP_MOST;
            case SHARDS -> !tailBroken && distance >= 2.5 && distance <= 6.5;
            case STAGGER -> false;
        };
    }

    /**
     * The next attack, or null when it has to come closer first. It never does the same thing twice while it has a choice.
     *
     * @param distance in blocks, on the ground
     * @param angle    direction of the target, 0 in front
     * @param roll     random, from 0 to 1 excluded
     */
    @Nullable
    public static CorvalithMove choose(double distance, double angle, boolean tailBroken, @Nullable CorvalithMove last, double roll) {
        List<CorvalithMove> suitable = Arrays.stream(values()).filter(move -> move.suits(distance, angle, tailBroken)).toList();
        List<CorvalithMove> fresh = suitable.stream().filter(move -> move != last).toList();
        List<CorvalithMove> choice = fresh.isEmpty() ? suitable : fresh;
        return choice.isEmpty() ? null : choice.get((int) (roll * choice.size()));
    }

    /** How much of the leap is done in one tick, in blocks, to land just before a target at this distance. */
    public static double leapStep(double distance) {
        return Math.clamp(distance - 0.8, 0, LEAP_MOST) / LEAP_TICKS;
    }
}
