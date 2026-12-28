package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.harm.rules.HarmProfile;

import java.util.List;

/**
 * What the Galevolt does in a fight. Every tick written here is one of the ordinary rhythm; its rage makes the preparations shorter, see {@link #moment}.
 * Distances are in blocks from its middle, for one of the ordinary size. The order is the one sent to clients: add at the end.
 */
public enum GalevoltMove implements BeastAction {
    /** Head up, wings spread, from {@link #CRIES} on. Pushes back and slows those who are close. */
    ROAR(BeastMove.harmless(50)),
    /** One wing mows the ground in front, its blade first. */
    LEFT_SWEEP(new BeastMove(44, 14, 18, 22, 35, HarmProfile.blow(35), false, new Zone(8.5, 3, 16, 90, -40))),
    RIGHT_SWEEP(new BeastMove(44, 14, 18, 22, 35, HarmProfile.blow(35), false, new Zone(8.5, 3, 16, -90, 40))),
    /** One wing goes up, stays there, then falls. */
    LEFT_SLAM(new BeastMove(62, 20, 26, 27, 60, HarmProfile.blow(60), true, new Zone(8, 4.5, 22, 15, 15))),
    RIGHT_SLAM(new BeastMove(62, 20, 26, 27, 60, HarmProfile.blow(60), true, new Zone(8, 4.5, 22, -15, -15))),
    /** The horns fold in front of the muzzle, then it runs straight ahead while it hurts. */
    HORN_CHARGE(new BeastMove(74, 22, 24, 44, 55, HarmProfile.blow(50), false, new Zone(5.5, 4, 35, 0, 0))),
    /** The whole body turns once. */
    TAIL_SWEEP(new BeastMove(54, 14, 18, 27, 40, HarmProfile.blow(40), false, new Zone(9, 2.6, 18, 180, -180))),
    /** Leaves the ground at {@link BeastMove#lockFrom}, turns in the air and falls on one wing when it hurts. */
    LEAP(new BeastMove(70, 18, 38, 40, 60, HarmProfile.blow(60), true, new Zone(6.5, 4, 180, 0, 0))),
    /** Falls on its target with both wings. Whoever is caught stays there up to {@link #RELEASES}: bitten at {@link #BITES}, then shocked at {@link #SHOCKS}. */
    PIN(new BeastMove(84, 16, 20, 26, 15, HarmProfile.blow(30), false, new Zone(5.5, 4, 30, 0, 0))),
    /** A burst all around. */
    DISCHARGE(new BeastMove(46, 16, 20, 23, 30, HarmProfile.blow(20).with(Element.THUNDER, 1), false, new Zone(7.5, 5, 180, 0, 0))),
    /** The horns fold and lightning falls on it while it gathers, for long, then a straight beam leaves the muzzle while it hurts. The zone is not used: {@link #BEAM_RANGE}. */
    BEAM(new BeastMove(168, 84, 92, 132, 55, HarmProfile.blow(40).with(Element.THUNDER, 1), false, new Zone(32, 5, 5, 0, 0))),
    /**
     * From the sky, where it does not move any more: the charge climbs from the tail to the neck and the organs come out up to 94, the horns fold and arcs run
     * everywhere. When it has gathered everything it aims at where its target is, and a much larger beam goes there. It does not follow anybody.
     * {@link #LANDING} then {@link #EXHAUSTED} follow.
     */
    ULTIMATE(new BeastMove(220, 132, 144, 204, 95, HarmProfile.blow(90).with(Element.THUNDER, 1), true, new Zone(40, 7, 8, 0, 0))),
    /** Low, wings on the ground, out of breath. */
    EXHAUSTED(BeastMove.harmless(80)),
    /** A part has just broken. */
    STAGGER(BeastMove.harmless(60)),
    /** It has just been shot down: on its side, it struggles and gets up. */
    CRASH(BeastMove.harmless(120)),
    /** Crouches, then leaves the ground at {@link #RISES}. */
    TAKEOFF(BeastMove.harmless(36)),
    /** Comes down with its wings open, and touches the ground at {@link #TOUCHES}. */
    LANDING(BeastMove.harmless(40)),
    /** Wounded in the air: it falls, as long as it takes. {@link #CRASH} follows on the ground. */
    FALL(BeastMove.harmless(60)),
    /** The beam, from the sky. It hovers. */
    AIR_BEAM(new BeastMove(132, 68, 76, 110, 45, HarmProfile.blow(35).with(Element.THUNDER, 1), false, new Zone(40, 5, 5, 0, 0))),
    /** From the sky on its target, one wing first. It hits the ground as it begins to hurt, and stays there. */
    DIVE(new BeastMove(68, 16, 30, 32, 60, HarmProfile.blow(60), true, new Zone(6.5, 4, 180, 0, 0))),
    /** Glides low through its target, both blades out, while it hurts, then climbs again. */
    SWOOP(new BeastMove(60, 14, 18, 42, 40, HarmProfile.blow(40), false, new Zone(6, 4, 70, 0, 0)));

    public static final int CRIES = 18, CRIES_TO = 34;
    public static final int BITES = 36, SHOCKS = 48, RELEASES = 58;
    /** What happens to whoever is caught by {@link #PIN}, after its own blow. */
    public static final BeastMove PIN_BITE = held(25, HarmProfile.blow(30)), PIN_SHOCK = held(20, HarmProfile.blow(20).with(Element.THUNDER, 1));
    public static final int RISES = 16, TOUCHES = 24;
    public static final double BEAM_RANGE = 32, AIR_BEAM_RANGE = 40, ULTIMATE_RANGE = 40;
    /** How much of the preparation is left in its rage. */
    private static final float RAGE_PREPARES = 0.8f;

    private final BeastMove move;

    GalevoltMove(BeastMove move) {
        this.move = move;
    }

    private static BeastMove held(float damage, HarmProfile harm) {
        return new BeastMove(1, 0, 0, 0, damage, harm, false, new Zone(0, 0, 0, 0, 0));
    }

    @Override
    public BeastMove move() {
        return move;
    }

    @Override
    public List<BeastMove> strikes() {
        return this == PIN ? List.of(move, PIN_BITE, PIN_SHOCK) : BeastAction.super.strikes();
    }

    /** Begins and stays in the air, or only begins there. */
    public boolean isFromTheAir() {
        return this == LANDING || this == FALL || this == AIR_BEAM || this == ULTIMATE || this == DIVE || this == SWOOP;
    }

    public boolean isBeam() {
        return this == BEAM || this == AIR_BEAM || this == ULTIMATE;
    }

    /** How far it is, from 0 to 1, in gathering the lightning of its beam. It holds it until the beam ends. */
    public float gathers(float moment) {
        return !isBeam() || moment > move.hitsTo() ? 0 : Math.clamp(moment / move.lockFrom(), 0, 1);
    }

    /** The horns are folded in front of the muzzle at some moment. */
    public boolean foldsHorns() {
        return isBeam() || this == HORN_CHARGE;
    }

    public boolean isAttack() {
        return move.damage() > 0;
    }

    /** Real ticks of the preparation. */
    private int prepares(boolean rage) {
        return rage && isAttack() ? Math.round(move.lockFrom() * RAGE_PREPARES) : move.lockFrom();
    }

    /** How long it really takes. */
    public int length(boolean rage) {
        return move.ticks() - move.lockFrom() + prepares(rage);
    }

    /** The tick of the ordinary rhythm that this real one stands for. Once it is prepared, one goes by at a time. */
    public float moment(float ticks, boolean rage) {
        int before = prepares(rage);
        return before == 0 ? ticks : ticks < before ? ticks * move.lockFrom() / before : ticks - before + move.lockFrom();
    }

    /** How far the body has turned, in degrees, positive to the left. The tail is where the zone is. */
    @Override
    public double turn(double moment) {
        return this == TAIL_SWEEP && moment >= move.hitsFrom() && moment <= move.hitsTo() + 1 ? move.angle(moment) - 180 : 0;
    }
}
