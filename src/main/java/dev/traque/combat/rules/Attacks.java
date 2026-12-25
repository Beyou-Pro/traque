package dev.traque.combat.rules;

/** Timings, damage and blade path of the attacks. Pure Java, like {@link CombatRules}. */
public final class Attacks {
    public static final int CHARGE_LEVEL_TICKS = 12;
    public static final int MAX_CHARGE = 3;
    /** Held longer than this, the charge drops back to level 2. */
    public static final int OVERHELD_TICKS = 48;
    /** Held this long, the cleave starts by itself. */
    public static final int FORCED_RELEASE_TICKS = 70;

    /** Hits from one tick to the other included. From {@code cancelFrom}, another action can cut the move short. */
    public record Move(int ticks, int hitsFrom, int hitsTo, int cancelFrom) {}

    private static final Move CLEAVE = new Move(26, 5, 8, 14);

    private static final float[] CLEAVE_DAMAGE = {10, 16, 24, 36};

    // Distances from the body, along the blade. The tip is where the visible blade ends.
    private static final double HILT = 0.6, TIP = 2.6;
    private static final double SHOULDER_HEIGHT = 1.4;
    /** Angles above the horizon in front of the player: past 90 degrees the blade is behind. */
    private static final double BEHIND = Math.toRadians(135), GROUND = -Math.asin((SHOULDER_HEIGHT - 0.05) / TIP);

    private Attacks() {}

    /** The blade at one moment, in blocks from the player's feet: x to the left, y up, z forward. */
    public record Blade(double hiltX, double hiltY, double hiltZ, double tipX, double tipY, double tipZ) {}

    /** The attack being made, or null outside an attack. */
    public static Move move(CombatState state) {
        return state.stance() == Stance.CLEAVING ? CLEAVE : null;
    }

    /** Whether a charge is building up. */
    public static boolean isCharging(CombatState state) {
        return state.stance() == Stance.CHARGING;
    }

    /** Charge level reached after this many ticks of charging, from 0 to 3. */
    public static int chargeLevel(int ticks) {
        return ticks > OVERHELD_TICKS ? MAX_CHARGE - 1 : Math.min(MAX_CHARGE, ticks / CHARGE_LEVEL_TICKS);
    }

    /** Whether the blade can hurt during this tick. */
    public static boolean isHitting(CombatState state) {
        Move move = move(state);
        return move != null && state.ticks() >= move.hitsFrom() && state.ticks() <= move.hitsTo();
    }

    /** Damage of the current attack, 0 outside an attack. */
    public static float damage(CombatState state) {
        return state.stance() == Stance.CLEAVING ? CLEAVE_DAMAGE[Math.clamp(state.charge(), 0, MAX_CHARGE)] : 0;
    }

    /**
     * The blade during an attack, with {@code ticks} fractional so that callers can sample between two ticks.
     * It crosses its whole path between the first and the last hit tick, and waits at either end otherwise.
     */
    public static Blade blade(CombatState state, double ticks) {
        Move move = move(state);
        double progress = Math.clamp((ticks - move.hitsFrom()) / (move.hitsTo() - move.hitsFrom()), 0.0, 1.0);
        double angle = BEHIND + (GROUND - BEHIND) * progress;
        double up = Math.sin(angle), forward = Math.cos(angle);
        return new Blade(0, SHOULDER_HEIGHT + HILT * up, HILT * forward, 0, SHOULDER_HEIGHT + TIP * up, TIP * forward);
    }
}
