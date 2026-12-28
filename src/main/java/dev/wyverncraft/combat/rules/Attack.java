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
 */
@AddonApi
public record Attack(Move move, BladePath path, @Nullable PhysicalType own, List<Integer> motion, int stepFrom, int stepTo, double step,
                     double push, int bracedTo) {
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
        return new Attack(move, path, null, Arrays.stream(motion).boxed().toList(), 0, -1, 0, 0, -1);
    }

    /** A blow of the shoulder, the foot, the shaft: the edge and the element do not matter. */
    public static Attack body(Move move, BladePath path, PhysicalType type, int motion) {
        return new Attack(move, path, type, List.of(motion), 0, -1, 0, 0, -1);
    }

    /** Carries the player this many blocks forward during each of these ticks, both included. */
    public Attack advance(int from, int to, double blocksPerTick) {
        return new Attack(move, path, own, motion, from, to, blocksPerTick, push, bracedTo);
    }

    /** Pushes harder: 0.4 is about what the game does for any blow. */
    public Attack push(double strength) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, strength, bracedTo);
    }

    /** Until this tick, half of a blow is taken without flinching. */
    public Attack bracedTo(int tick) {
        return new Attack(move, path, own, motion, stepFrom, stepTo, step, push, tick);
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
