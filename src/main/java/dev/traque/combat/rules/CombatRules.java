package dev.traque.combat.rules;

import static dev.traque.combat.rules.Stance.*;

/** Pure combat rules: no Minecraft class here, so they can be tested alone. */
public final class CombatRules {
    public static final float MAX_STAMINA = 100;
    public static final int DRAW_TICKS = 8;
    public static final int SHEATHE_TICKS = 16;
    public static final int ROLL_TICKS = 12;
    public static final int ROLL_SAFE_FROM = 2;
    public static final int ROLL_SAFE_TO = 6;
    public static final float ROLL_COST = 25;
    public static final float DRAWN_SPEED = 0.6f;

    /** A move this young still becomes the upswing when the second mouse button follows the first. */
    public static final int BOTH_TICKS = 3;

    /** The shoulder takes this part of a blow, without being pushed back. */
    public static final float BRACED_DAMAGE = 0.5f;

    private static final float REGEN_PER_TICK = MAX_STAMINA / 80;

    private CombatRules() {}

    /** The state after the action, or the same instance when the action is refused. */
    public static CombatState tryStart(CombatState state, CombatAction action) {
        Stance stance = state.stance();
        float stamina = state.stamina();
        boolean free = stance == DRAWN || canCancel(state);
        return switch (action) {
            case DRAW -> stance == SHEATHED ? new CombatState(DRAWING, 0, stamina, true) : state;
            case SHEATHE -> stance == DRAWN ? new CombatState(SHEATHING, 0, stamina, false) : state;
            case ROLL -> stamina >= ROLL_COST
                    && (free || stance == SHEATHED || stance == SHEATHING || Attacks.isCharging(state))
                    // Rolling out of SHEATHING cancels it, so the weapon stays out.
                    ? new CombatState(ROLLING, 0, stamina - ROLL_COST, stance != SHEATHED) : state;
            case PRIMARY -> free ? begin(CHARGING, stamina, nextCombo(state)) : state;
            case RELEASE -> Attacks.isCharging(state) ? strike(state, state.ticks(), stamina) : state;
            case SECONDARY -> {
                if (stance == CHARGING || stance == SWEEPING && free) {
                    yield begin(TACKLING, stamina, Math.min(state.combo() + 1, Attacks.LAST_COMBO));
                }
                yield free ? begin(stance == TACKLING ? LEAPING : SWEEPING, stamina, 0) : state;
            }
            case BOTH -> free || state.ticks() <= BOTH_TICKS
                    && (stance == CHARGING || stance == SWEEPING || stance == TACKLING || stance == LEAPING
                    // The left button was tapped, not held.
                    || stance == CLEAVING && state.charge() == 0)
                    ? begin(COILING, stamina, 0) : state;
        };
    }

    private static CombatState begin(Stance stance, float stamina, int combo) {
        return new CombatState(stance, 0, stamina, true, 0, combo);
    }

    /** Step of a cleave charged from here. */
    private static int nextCombo(CombatState state) {
        return switch (state.stance()) {
            case CLEAVING -> (state.combo() + 1) % (Attacks.LAST_COMBO + 1);
            case TACKLING -> state.combo();
            default -> 0;
        };
    }

    /** Whether the current attack is far enough to be cut short by another action. */
    private static boolean canCancel(CombatState state) {
        var move = Attacks.move(state);
        return move != null && state.ticks() >= move.cancelFrom();
    }

    /** The blow that ends a charge. */
    private static CombatState strike(CombatState state, int chargedTicks, float stamina) {
        return new CombatState(state.stance() == COILING ? RISING : CLEAVING, 0, stamina, true, Attacks.chargeLevel(chargedTicks), state.combo());
    }

    /** The state one tick later. */
    public static CombatState tick(CombatState state) {
        boolean paused = state.stance() == ROLLING || Attacks.isCharging(state);
        float stamina = paused ? state.stamina() : Math.min(MAX_STAMINA, state.stamina() + REGEN_PER_TICK);
        int ticks = state.ticks() + 1;
        if (ticks >= duration(state)) {
            return Attacks.isCharging(state) ? strike(state, ticks, stamina)
                    : new CombatState(state.armed() ? DRAWN : SHEATHED, 0, stamina, state.armed());
        }
        return new CombatState(state.stance(), ticks, stamina, state.armed(), state.charge(), state.combo());
    }

    private static int duration(CombatState state) {
        return switch (state.stance()) {
            case DRAWING -> DRAW_TICKS;
            case SHEATHING -> SHEATHE_TICKS;
            case ROLLING -> ROLL_TICKS;
            case CHARGING, COILING -> Attacks.FORCED_RELEASE_TICKS;
            case SHEATHED, DRAWN -> Integer.MAX_VALUE;
            case CLEAVING, SWEEPING, TACKLING, LEAPING, RISING -> Attacks.move(state).ticks();
        };
    }

    /** Whether the shoulder is forward and takes blows without flinching. */
    public static boolean isBraced(CombatState state) {
        return state.stance() == TACKLING && state.ticks() <= 10;
    }

    public static boolean isInvulnerable(CombatState state) {
        return state.stance() == ROLLING && state.ticks() >= ROLL_SAFE_FROM && state.ticks() <= ROLL_SAFE_TO;
    }

    /** Whether the player can neither walk nor jump. */
    public static boolean isRooted(CombatState state) {
        return Attacks.isCharging(state) || Attacks.move(state) != null;
    }

    public static float speedMultiplier(CombatState state) {
        return state.stance() == SHEATHED ? 1 : isRooted(state) ? 0 : DRAWN_SPEED;
    }

    public static boolean canSprint(CombatState state) {
        return state.stance() == SHEATHED;
    }

    public static boolean canUseItems(CombatState state) {
        return state.stance() == SHEATHED;
    }
}
