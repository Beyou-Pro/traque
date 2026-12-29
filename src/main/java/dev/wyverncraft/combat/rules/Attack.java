package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;
import dev.wyverncraft.combat.rules.BladePath.Blade;
import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.PhysicalType;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;

/**
 * One attack of a {@link Moveset}. Start from {@link #blade} or {@link #body}.
 *
 * @param own      how it hurts when the blade does not touch, or null for a blow of the blade
 * @param motion   percent of the raw strength of the weapon, by charge level. Above the last one, the last one counts.
 * @param step     blocks it carries the player forward during each tick, from {@code stepFrom} to {@code stepTo} included
 * @param push     how hard it pushes what it hurts, besides what the game and the charge do
 * @param bracedTo last tick during which the player takes half of a blow without flinching, or -1
 * @param heft     what it does to a creature besides its damage
 * @param flow     how it goes on by itself
 * @param focus    what it does to an open wound
 */
@AddonApi
public record Attack(Move move, BladePath path, @Nullable PhysicalType own, List<Integer> motion, int stepFrom, int stepTo, double step,
                     double push, int bracedTo, Heft heft, Flow flow, Focus focus) {
    /**
     * @param stun    what a blow on the head adds towards stunning a creature
     * @param exhaust what any blow adds towards exhausting it
     * @param lift    blocks per tick at which it throws a small creature up
     * @param shock   blocks around the last place of the blade where the ground shakes: half of the damage for those who were not hit
     */
    public record Heft(float stun, float exhaust, double lift, double shock) {
        public static final Heft NONE = new Heft(0, 0, 0, 0);
    }

    /**
     * @param every ticks after which it can hurt the same creature again, 0 for never
     * @param steer degrees by which the hunter can turn it at each tick
     * @param leap  blocks per tick at which the hunter leaves the ground when it begins
     * @param then  name of the attack that follows by itself, or empty
     */
    public record Flow(int every, double steer, double leap, String then) {
        public static final Flow NONE = new Flow(0, 0, 0, "");
    }

    /**
     * SEIZES: takes hold of an open wound within reach, and of its creature. Only then does {@link Flow#then} follow, from the tick on which another
     * action could; otherwise it goes to its own end. BURSTS: the big attack that follows, which cuts at each of its rounds and
     * tears the wound open at the last one. HOLDS: a blow between the two, on the wound if it meets the creature.
     */
    public enum Focus { NONE, SEIZES, HOLDS, BURSTS;

        /** Whether a wound is already taken when it begins. */
        public boolean goesOn() {
            return this == HOLDS || this == BURSTS;
        }
    }

    /** Part of the elemental value that every blow of the blade uses, besides its motion. */
    private static final float BLADE_ELEMENT = 0.4f;
    private static final double PUSH_PER_CHARGE = 0.25;

    public Attack {
        motion = List.copyOf(motion);
        if (motion.isEmpty()) {
            throw new IllegalArgumentException("An attack needs a strength");
        }
    }

    /**
     * A blow of the weapon: it hurts like the weapon does, carries its element and wears its edge.
     *
     * @param motion percent of the raw strength of the weapon, at each charge level. One number for an attack without charge.
     */
    public static Attack blade(Move move, BladePath path, int... motion) {
        return new Attack(move, path, null, Arrays.stream(motion).boxed().toList(), 0, -1, 0, 0, -1, Heft.NONE, Flow.NONE, Focus.NONE);
    }

    /** A blow of the shoulder, the foot, the shaft: the edge and the element do not matter. */
    public static Attack body(Move move, BladePath path, PhysicalType type, int motion) {
        return new Attack(move, path, type, List.of(motion), 0, -1, 0, 0, -1, Heft.NONE, Flow.NONE, Focus.NONE);
    }

    /** Carries the player this many blocks forward during each of these ticks, both included. */
    public Attack advance(int from, int to, double blocksPerTick) {
        return new Attack(move, path, own, motion, from, to, blocksPerTick, push, bracedTo, heft, flow, focus);
    }

    /** Pushes harder: 0.4 is about what the game does for any blow. */
    public Attack push(double strength) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, strength, bracedTo, heft, flow, focus);
    }

    /** Until this tick, half of a blow is taken without flinching. */
    public Attack bracedTo(int tick) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, push, tick, heft, flow, focus);
    }

    public Attack heft(Heft value) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, push, bracedTo, value, flow, focus);
    }

    public Attack flow(Flow value) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, push, bracedTo, heft, value, focus);
    }

    public Attack focus(Focus value) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, push, bracedTo, heft, flow, value);
    }

    /** Whether it begins one more round at this tick: from then on it can hurt again those that it already hurt. */
    public boolean isRound(int ticks) {
        return flow.every > 0 && hits(ticks) && (ticks - move.hitsFrom()) % flow.every == 0;
    }

    /** Whether this tick belongs to the last round, the only one of most attacks. */
    public boolean isLastRound(int ticks) {
        return flow.every <= 0 || ticks > move.hitsTo() - 1 - (move.hitsTo() - move.hitsFrom()) % flow.every;
    }

    public boolean usesBlade() {
        return own == null;
    }

    boolean hits(int ticks) {
        return ticks >= move.hitsFrom() && ticks <= move.hitsTo();
    }

    /** @param blade how the weapon hurts */
    public Blow blow(PhysicalType blade, int charge) {
        float part = motion.get(Math.clamp(charge, 0, motion.size() - 1)) / 100f;
        return own == null ? new Blow(blade, part, BLADE_ELEMENT + part) : new Blow(own, part, 0);
    }

    /** Blocks the attack itself carries the player forward during this tick. */
    public double advance(int ticks) {
        return ticks >= stepFrom && ticks <= stepTo ? step : 0;
    }

    /** What to add to the push that the game gives to anything hurt. */
    public double push(int charge) {
        return push + PUSH_PER_CHARGE * charge;
    }

    /**
     * What hurts, with {@code ticks} fractional so that callers can sample between two ticks. It crosses its whole path between the first and the
     * last hit tick, and waits at either end otherwise.
     */
    public Blade blade(double ticks) {
        return path.at(Math.clamp((ticks - move.hitsFrom()) / (move.hitsTo() - move.hitsFrom()), 0.0, 1.0));
    }
}
