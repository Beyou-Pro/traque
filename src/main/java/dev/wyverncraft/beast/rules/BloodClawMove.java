package dev.wyverncraft.beast.rules;

import dev.wyverncraft.beast.rules.BeastMove.Zone;
import dev.wyverncraft.harm.rules.HarmProfile;

import java.util.List;

/**
 * What the BloodClaw does in a fight, each in three phases: it prepares, strikes, then recovers. Every tick written here is one of the
 * ordinary rhythm; {@link Tempo} makes the first and the last phase shorter or longer. Distances are in blocks from its middle, for one of
 * the ordinary size. The order is the one sent to clients: add at the end.
 */
public enum BloodClawMove implements BeastAction {
    /** Two slashes in front, one step with each. */
    SLASH(8, 10, 10, 4.6, 35, slash(8, true), slash(13, false)),
    /** A straight rush that ends with its jaws. */
    BITE(10, 8, 16, 8.5, 18, new Blow(12, 18, 45, 40, false, false, 1.1, true, new Zone(4.2, 2.6, 16, 0, 0))),
    /** Leaps backwards, then comes back at once to bite whoever followed. */
    FEINT(6, 18, 14, 5, 35, new Blow(16, 24, 30, 30, false, false, 0.7, true, new Zone(4.2, 2.6, 18, 0, 0))),
    /** A leap on its target, its claws first. */
    POUNCE(12, 14, 16, 12.5, 18, new Blow(23, 26, 30, 40, false, true, 0.5, true, new Zone(3, 2.6, 180, 0, 0))),
    /** Clings to a wall for two seconds, then dives from it. */
    RICOCHET(46, 10, 24, 16, 180, new Blow(53, 56, 60, 60, true, true, 0.6, true, new Zone(4, 3, 180, 0, 0))),
    /** The whole body turns once and the bones of its tail mow the ground around. Can be jumped over. */
    SWEEP(10, 10, 18, 5.4, 180, sweep(10, 19)),
    /** Rears, then falls on its claws. They stay stuck in the ground. */
    SLAM(18, 6, 30, 4.4, 25, new Blow(20, 22, 60, 60, true, true, 0.4, true, new Zone(4.4, 3, 35, 0, 0)),
            new Blow(22, 23, 25, 35, false, false, 0.8, false, new Zone(6.4, 1, 50, 0, 0))),
    /** Only in its fury: four slashes, a rush, then the tail. */
    FLURRY(16, 50, 40, 6.5, 30, slash(16, true), slash(23, false), slash(30, true), slash(37, false),
            new Blow(48, 53, 45, 40, false, false, 0.6, true, new Zone(4.2, 2.6, 16, 0, 0)), sweep(56, 65)),
    /** Hurts nobody, but stuns those who are close. */
    ROAR(8, 10, 12, 0, 0),
    /** A part has just broken. */
    STAGGER(1, 32, 10, 0, 0),
    /** The claws of a leg have just broken: it falls on its side. */
    TOPPLE(1, 58, 22, 0, 0),
    /** Devours a piece of meat, once in its life. */
    FEAST(10, 80, 10, 0, 0);

    /** @param fury   shorter preparations, stronger blows
     *  @param tired  longer openings */
    public record Tempo(boolean fury, boolean tired) {
        public static final Tempo ORDINARY = new Tempo(false, false);
    }

    /**
     * One part of an attack that hurts.
     *
     * @param claws  makes bleed
     * @param push   thrown away at this speed
     * @param fresh  also hurts those that the blow before has touched
     */
    public record Blow(int from, int to, float damage, float impact, boolean heavy, boolean claws, double push, boolean fresh, Zone zone) {
        /** For one of this size. */
        public BeastMove rules(double scale, double reach, double strength) {
            return new BeastMove(to + 1, from, from, to, (float) (damage * strength), HarmProfile.blow(impact), heavy,
                    new Zone(zone.reach() * reach, zone.height(), zone.halfWidth(), zone.from(), zone.to())).scaled(scale);
        }
    }

    public static final float FURY_DAMAGE = 1.2f, FURY_WEAKNESS = 1.15f, FURY_SPEED = 1.25f;
    private static final double FURY_PREPARES = 0.75;
    private static final int LEAST_PREPARED = 6;

    /** It lands after exactly this many ticks on flat ground, whatever the distance. */
    public static final int LEAP_TICKS = 14;
    public static final double LEAP_UP = 0.52, LEAP_MOST = 12;
    /** Of the feint: backwards, then forward. */
    public static final int BACK_TICKS = 8;
    public static final double BACK_STEP = 0.62, BACK_UP = 0.28, RETURN_STEP = 0.7;
    public static final double RUSH_STEP = 0.7, SLASH_STEP = 0.42;
    /** Ticks to reach the wall, and to come down from it. */
    public static final int CLIMB_TICKS = 7, DIVE_TICKS = 10;
    public static final double WALL_WITHIN = 10, WALL_HEIGHT = 4;
    /** The flurry turns once more between these two ticks, before its rush. */
    private static final int FLURRY_AIMS_FROM = 42, FLURRY_AIMS_TO = 47;
    /** A tail without its bones: 4 blocks instead of 6. */
    public static final double SHORT_TAIL = 4 / 6.0;
    public static final double DULL_JAWS = 0.8, DULL_SLAM = 0.6;
    public static final double ROARS_WITHIN = 10;
    public static final int STUN_TICKS = 16;

    private final int prepares, strikes, recovers;
    private final double furthest, aside;
    private final List<Blow> blows;
    private final BeastMove rules;

    /** @param furthest where its target may be when it begins, and {@code aside} how many degrees from its front */
    BloodClawMove(int prepares, int strikes, int recovers, double furthest, double aside, Blow... blows) {
        this.prepares = prepares;
        this.strikes = strikes;
        this.recovers = recovers;
        this.furthest = furthest;
        this.aside = aside;
        this.blows = List.of(blows);
        rules = BeastMove.harmless(ticks());
    }

    private static Blow slash(int from, boolean right) {
        int side = right ? -30 : 30;
        return new Blow(from, from + 3, 14, 20, false, true, 0.15, true, new Zone(4.5, 3, 22, side, -side));
    }

    private static Blow sweep(int from, int to) {
        return new Blow(from, to, 45, 40, false, false, 1.3, true, new Zone(6, 0.9, 24, 180, -180));
    }

    /** Of the whole move, in the ordinary rhythm. What hurts is in {@link #blows}. */
    @Override
    public BeastMove move() {
        return rules;
    }

    public List<Blow> blows() {
        return blows;
    }

    @Override
    public List<BeastMove> strikes() {
        return blows.stream().filter(Blow::fresh).map(blow -> blow.rules(1, 1, 1)).toList();
    }

    /** The first tick when it no longer follows its target. */
    public int strikesFrom() {
        return prepares;
    }

    public int recoversFrom() {
        return prepares + strikes;
    }

    /** In the ordinary rhythm. */
    public int ticks() {
        return prepares + strikes + recovers;
    }

    public boolean aims(double ticks) {
        return ticks < prepares || this == FLURRY && ticks >= FLURRY_AIMS_FROM && ticks < FLURRY_AIMS_TO;
    }

    public boolean isAttack() {
        return !blows.isEmpty();
    }

    /** Whether it can begin against a target there. */
    public boolean suits(double distance, double angle) {
        return distance <= furthest && Math.abs(angle) <= aside;
    }

    public double furthest() {
        return furthest;
    }

    private int prepares(Tempo tempo) {
        return !tempo.fury || prepares <= LEAST_PREPARED ? prepares : Math.max(LEAST_PREPARED, (int) Math.round(prepares * FURY_PREPARES));
    }

    private int recovers(Tempo tempo) {
        return tempo.tired && isAttack() ? recovers * 2 : recovers;
    }

    /** How long it really takes. */
    public int length(Tempo tempo) {
        return prepares(tempo) + strikes + recovers(tempo);
    }

    /** The tick of the ordinary rhythm that this real one stands for. A strike always goes by one tick at a time. */
    public float moment(float ticks, Tempo tempo) {
        int before = prepares(tempo);
        if (ticks < before) {
            return ticks * prepares / before;
        }
        float since = ticks - before;
        return prepares + (since < strikes ? since : strikes + (since - strikes) * recovers / recovers(tempo));
    }

    /** How far the body has turned, in degrees, positive to the left. The tail is where the zone is. */
    @Override
    public double turn(double moment) {
        return this == SWEEP || this == FLURRY ? spin(blows.getLast(), moment) : 0;
    }

    private static double spin(Blow sweep, double moment) {
        double progress = (moment - sweep.from) / (sweep.to + 1.0 - sweep.from);
        return progress <= 0 || progress >= 1 ? 0 : -360 * progress;
    }

    /** How much of the leap is done in one tick, to land on a target at this distance. */
    public static double leapStep(double distance) {
        return Math.clamp(distance - 1, 0, LEAP_MOST) / LEAP_TICKS;
    }
}
