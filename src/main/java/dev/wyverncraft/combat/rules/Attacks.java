package dev.wyverncraft.combat.rules;

import dev.wyverncraft.damage.rules.Blow;
import dev.wyverncraft.damage.rules.PhysicalType;

/** Timings, strength and blade path of the attacks. Pure Java, like {@link CombatRules}. */
public final class Attacks {
    public static final int CHARGE_LEVEL_TICKS = 12;
    public static final int MAX_CHARGE = 3;
    /** Held longer than this once the last level is reached, the charge drops back to level 2. */
    public static final int OVERHELD_TICKS = 12;
    /** Held this long, the cleave starts by itself. */
    public static final int FORCED_RELEASE_TICKS = 70;
    public static final int LAST_COMBO = 2;

    /** Hits from one tick to the other included. From {@code cancelFrom}, another action can cut the move short. */
    public record Move(int ticks, int hitsFrom, int hitsTo, int cancelFrom) {}

    private static final Move[] CLEAVES = {new Move(26, 5, 8, 14), new Move(30, 7, 10, 18), new Move(48, 17, 20, 34)};
    private static final Move SWEEP = new Move(18, 4, 8, 11);
    private static final Move TACKLE = new Move(18, 3, 7, 10);
    private static final Move LEAP = new Move(26, 7, 11, 17);
    private static final Move RISE = new Move(24, 6, 10, 15);
    private static final Move KICK = new Move(14, 4, 6, 9);

    /** Percent of the raw strength of the weapon, by charge level. */
    private static final int[][] CLEAVE_MOTION = {{20, 32, 48, 72}, {24, 40, 60, 88}, {36, 64, 100, 150}};
    private static final int[] RISE_MOTION = {24, 38, 56, 84};
    /** Part of the elemental value that every blow of the blade uses, besides its motion. */
    private static final float BLADE_ELEMENT = 0.4f;

    // Distances from the body, along the blade. The tip is where the visible blade ends.
    private static final double HILT = 0.6, TIP = 2.6;
    private static final double SHOULDER_HEIGHT = 1.4, WAIST_HEIGHT = 1;
    /** Angles above the horizon in front of the player: past 90 degrees the blade is behind. */
    private static final double BEHIND = Math.toRadians(135), GROUND = -Math.asin((SHOULDER_HEIGHT - 0.05) / TIP);
    private static final double SWEEP_HALF_ANGLE = Math.toRadians(80), LEAP_HALF_ANGLE = Math.toRadians(100);

    private Attacks() {}

    /** The blade at one moment, in blocks from the player's feet: x to the left, y up, z forward. */
    public record Blade(double hiltX, double hiltY, double hiltZ, double tipX, double tipY, double tipZ) {}

    /** The attack being made, or null outside an attack. */
    public static Move move(CombatState state) {
        return switch (state.stance()) {
            case CLEAVING -> CLEAVES[Math.clamp(state.combo(), 0, LAST_COMBO)];
            case SWEEPING -> SWEEP;
            case TACKLING -> TACKLE;
            case LEAPING -> LEAP;
            case RISING -> RISE;
            case KICKING -> KICK;
            case SHEATHED, DRAWING, DRAWN, SHEATHING, ROLLING, DOWNED, CHARGING, COILING, GUARDING -> null;
        };
    }

    /** Whether a charge is building up, for a cleave or for the upswing. */
    public static boolean isCharging(CombatState state) {
        return state.stance() == Stance.CHARGING || state.stance() == Stance.COILING;
    }

    /** Charge level of whoever is charging, from 0 to 3. */
    public static int chargeLevel(CombatState state) {
        return chargeLevel(state.ticks(), state.handling());
    }

    static int chargeLevel(int ticks, Handling handling) {
        if (ticks > handling.chargedAt(MAX_CHARGE) + OVERHELD_TICKS) {
            return MAX_CHARGE - 1;
        }
        int level = 0;
        while (level < MAX_CHARGE && ticks >= handling.chargedAt(level + 1)) {
            level++;
        }
        return level;
    }

    /** Whether the blade, the shoulder or the foot can hurt during this tick. */
    public static boolean isHitting(CombatState state) {
        Move move = move(state);
        return move != null && state.ticks() >= move.hitsFrom() && state.ticks() <= move.hitsTo();
    }

    /**
     * What the current attack does, or null outside an attack.
     *
     * @param blade how the blade of the weapon hurts
     */
    public static Blow blow(CombatState state, PhysicalType blade) {
        return switch (state.stance()) {
            case CLEAVING -> blade(blade, CLEAVE_MOTION[Math.clamp(state.combo(), 0, LAST_COMBO)][Math.clamp(state.charge(), 0, MAX_CHARGE)]);
            case SWEEPING -> blade(blade, 14);
            case LEAPING -> blade(blade, 30);
            case RISING -> blade(blade, RISE_MOTION[Math.clamp(state.charge(), 0, MAX_CHARGE)]);
            case TACKLING -> new Blow(PhysicalType.CRUSHING, 0.1f, 0);
            case KICKING -> new Blow(PhysicalType.CRUSHING, 0.04f, 0);
            default -> null;
        };
    }

    private static Blow blade(PhysicalType type, int percent) {
        return new Blow(type, percent / 100f, BLADE_ELEMENT + percent / 100f);
    }

    /** Blocks the attack itself carries the player forward during this tick. */
    public static double advance(CombatState state) {
        int ticks = state.ticks();
        return switch (state.stance()) {
            case CLEAVING -> switch (state.combo()) {
                case 1 -> ticks >= 2 && ticks <= 5 ? 0.15 : 0;
                case 2 -> ticks >= 9 && ticks <= 14 ? 0.2 : 0;
                default -> 0;
            };
            case TACKLING -> ticks >= 1 && ticks <= 6 ? 0.25 : 0;
            case LEAPING -> ticks >= 2 && ticks <= 8 ? 0.36 : 0;
            default -> 0;
        };
    }

    /**
     * What hurts, with {@code ticks} fractional so that callers can sample between two ticks.
     * It crosses its whole path between the first and the last hit tick, and waits at either end otherwise.
     * For the tackle and the kick it is a short bar across the body, pushed forward.
     * Outside an attack the blade points straight ahead.
     */
    public static Blade blade(CombatState state, double ticks) {
        Move move = move(state);
        double progress = move == null ? 0
                : Math.clamp((ticks - move.hitsFrom()) / (move.hitsTo() - move.hitsFrom()), 0.0, 1.0);
        return switch (state.stance()) {
            case CLEAVING -> upright(BEHIND + (GROUND - BEHIND) * progress);
            case RISING -> upright(GROUND + (BEHIND - GROUND) * progress);
            case SWEEPING -> flat(SWEEP_HALF_ANGLE * (2 * progress - 1));
            case LEAPING -> flat(LEAP_HALF_ANGLE * (2 * progress - 1));
            case TACKLING -> bar(0.5, 1.1, 1.2 * progress);
            case KICKING -> bar(0.3, 0.9, 0.4 + 1.1 * progress);
            default -> flat(0);
        };
    }

    private static Blade upright(double angle) {
        double up = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(0, SHOULDER_HEIGHT + HILT * up, HILT * forward, 0, SHOULDER_HEIGHT + TIP * up, TIP * forward);
    }

    private static Blade flat(double angle) {
        double left = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(HILT * left, WAIST_HEIGHT, HILT * forward, TIP * left, WAIST_HEIGHT, TIP * forward);
    }

    private static Blade bar(double halfWidth, double height, double forward) {
        return new Blade(-halfWidth, height, forward, halfWidth, height, forward);
    }
}
