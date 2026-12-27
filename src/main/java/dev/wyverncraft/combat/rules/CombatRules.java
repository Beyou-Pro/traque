package dev.wyverncraft.combat.rules;

import static dev.wyverncraft.combat.rules.Stance.*;

/** Pure combat rules: no Minecraft class here, so they can be tested alone. */
public final class CombatRules {
    public static final int DRAW_TICKS = 8;
    public static final int SHEATHE_TICKS = 16;
    public static final int ROLL_TICKS = 12;
    public static final int ROLL_SAFE_FROM = 2;
    public static final int ROLL_SAFE_TICKS = 5;
    public static final float ROLL_COST = 25;
    public static final float DRAWN_SPEED = 0.6f;

    /** A move this young still becomes the upswing when the second mouse button follows the first. */
    public static final int BOTH_TICKS = 3;

    /** Time after having drawn the weapon during which an attack still counts as part of it. */
    public static final int FRESH_TICKS = 10;

    /** The guard cannot be lowered sooner, so tapping the key is not a way to always guard perfectly. */
    public static final int GUARD_MIN_TICKS = 10;
    /** A blow blocked before this tick is a perfect guard. */
    public static final int PERFECT_GUARD_TICKS = 5;
    /** Time given by a perfect guard to start the last cleave. */
    public static final int OPENING_TICKS = 40;
    /** Half of the 120 degrees covered by the guard. */
    public static final double GUARD_HALF_ANGLE = 60;
    /** The shoulder takes this part of a blow, without being pushed back. */
    public static final float BRACED_DAMAGE = 0.5f;

    /** On the ground from DOWNED_LANDS on, getting up from DOWNED_RISES on. */
    public static final int DOWNED_TICKS = 44, DOWNED_LANDS = 10, DOWNED_RISES = 26;

    private CombatRules() {}

    /** For somebody without skills. */
    public static CombatState tryStart(CombatState state, CombatAction action) {
        return tryStart(state, action, Handling.NORMAL);
    }

    /**
     * The state after the action, or the same instance when the action is refused.
     *
     * @param handling of this player, for the whole move that begins
     */
    public static CombatState tryStart(CombatState state, CombatAction action, Handling handling) {
        CombatState next = start(state, action, handling.rollCost());
        return next == state ? state : next.withHandling(handling);
    }

    private static CombatState start(CombatState state, CombatAction action, float rollCost) {
        Stance stance = state.stance();
        Stamina stamina = state.stamina();
        boolean free = stance == DRAWN || canCancel(state);
        return switch (action) {
            case DRAW -> stance == SHEATHED ? new CombatState(DRAWING, 0, stamina, true).withFresh(true) : state;
            case SHEATHE -> stance == DRAWN ? new CombatState(SHEATHING, 0, stamina, false) : state;
            case ROLL -> stamina.current() >= rollCost
                    && (free || stance == SHEATHED || stance == SHEATHING || stance == GUARDING
                    || Attacks.isCharging(state))
                    // Rolling out of SHEATHING cancels it, so the weapon stays out.
                    ? new CombatState(ROLLING, 0, stamina.spend(rollCost), stance != SHEATHED) : state;
            case PRIMARY -> {
                if (state.opening() > 0 && (free || stance == GUARDING)) {
                    yield begin(CHARGING, stamina, Attacks.LAST_COMBO);
                }
                if (stance == GUARDING) {
                    yield begin(KICKING, stamina, 0);
                }
                yield free ? begin(CHARGING, stamina, nextCombo(state)).withFresh(isFresh(state)) : state;
            }
            case RELEASE -> Attacks.isCharging(state) ? strike(state, state.ticks(), stamina) : state;
            case SECONDARY -> {
                if (stance == CHARGING || stance == SWEEPING && free) {
                    yield begin(TACKLING, stamina, Math.min(state.combo() + 1, Attacks.LAST_COMBO));
                }
                yield free ? begin(stance == TACKLING ? LEAPING : SWEEPING, stamina, 0).withFresh(isFresh(state)) : state;
            }
            case BOTH -> free || state.ticks() <= BOTH_TICKS
                    && (stance == CHARGING || stance == SWEEPING || stance == TACKLING || stance == LEAPING
                    // The left button was tapped, not held.
                    || stance == CLEAVING && state.charge() == 0)
                    ? begin(COILING, stamina, 0).withFresh(isFresh(state)) : state;
            case GUARD -> free ? new CombatState(GUARDING, 0, stamina, true, 0, 0, state.opening()) : state;
            case LOWER -> stance == GUARDING && state.ticks() >= GUARD_MIN_TICKS
                    ? new CombatState(DRAWN, 0, stamina, true, 0, 0, state.opening()) : state;
        };
    }

    private static CombatState begin(Stance stance, Stamina stamina, int combo) {
        return new CombatState(stance, 0, stamina, true, 0, combo, 0);
    }

    /** Whether the attack that starts from here is the first one since the weapon was drawn. */
    private static boolean isFresh(CombatState state) {
        return state.fresh() && !canCancel(state) && (state.stance() != DRAWN || state.ticks() <= FRESH_TICKS);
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
    private static CombatState strike(CombatState state, int chargedTicks, Stamina stamina) {
        return new CombatState(state.stance() == COILING ? RISING : CLEAVING, 0, stamina, true, Attacks.chargeLevel(chargedTicks, state.handling()),
                state.combo(), 0).withFresh(state.fresh());
    }

    /** For somebody without skills. */
    public static CombatState tick(CombatState state) {
        return tick(state, 1);
    }

    /**
     * The state one tick later.
     *
     * @param refill factor of the stamina that comes back
     */
    public static CombatState tick(CombatState state, float refill) {
        Stamina stamina = state.stamina().tick(state.stance() == GUARDING || Attacks.isCharging(state), refill);
        int ticks = state.ticks() + 1;
        if (ticks >= duration(state)) {
            return Attacks.isCharging(state) ? strike(state, ticks, stamina)
                    : new CombatState(state.armed() ? DRAWN : SHEATHED, 0, stamina, state.armed()).withFresh(state.stance() == DRAWING);
        }
        return state.at(ticks).withStamina(stamina).withOpening(Math.max(0, state.opening() - 1));
    }

    private static int duration(CombatState state) {
        return switch (state.stance()) {
            case DRAWING -> DRAW_TICKS;
            case SHEATHING -> state.handling().sheatheTicks();
            case ROLLING -> ROLL_TICKS;
            case DOWNED -> state.handling().downedTicks();
            case CHARGING, COILING -> Attacks.FORCED_RELEASE_TICKS;
            case SHEATHED, DRAWN, GUARDING -> Integer.MAX_VALUE;
            case CLEAVING, SWEEPING, TACKLING, LEAPING, RISING, KICKING -> Attacks.move(state).ticks();
        };
    }

    /** Whether a guard raised this long ago is a perfect one. */
    public static boolean isPerfect(int ticks) {
        return ticks < PERFECT_GUARD_TICKS;
    }

    /** @param state what is left after the blow; the guard falls when it is not {@code held} */
    public record Block(CombatState state, boolean held, boolean perfect) {}

    /**
     * A blow meets the guard. The caller checks that it comes from the front.
     *
     * @param cost what is left to pay for the reaction. A perfect guard pays what it can, and always holds.
     */
    public static Block block(CombatState state, float cost) {
        Stamina left = state.stamina().spend(cost);
        if (isPerfect(state.ticks())) {
            return new Block(new CombatState(GUARDING, state.ticks(), left, true, 0, 0, OPENING_TICKS), true, true);
        }
        return cost > state.stamina().current() ? new Block(new CombatState(DRAWN, 0, left, true), false, false)
                : new Block(state.withStamina(left), true, false);
    }

    /** For somebody without skills. */
    public static CombatState knockDown(CombatState state) {
        return knockDown(state, Handling.NORMAL);
    }

    /** A heavy blow throws the hunter to the ground. The weapon stays where it was. */
    public static CombatState knockDown(CombatState state, Handling handling) {
        return new CombatState(DOWNED, 0, state.stamina(), state.armed()).withHandling(handling);
    }

    /** Blocks a thrown hunter flies during this tick. The slide on the ground makes the rest of the three blocks. */
    public static double thrown(int ticks) {
        return ticks < DOWNED_LANDS ? 0.27 : 0;
    }

    /** Whether the shoulder is forward and takes blows without flinching. */
    public static boolean isBraced(CombatState state) {
        return state.stance() == TACKLING && state.ticks() <= 10;
    }

    public static boolean isInvulnerable(CombatState state) {
        return state.stance() == DOWNED
                || state.stance() == ROLLING && state.ticks() >= ROLL_SAFE_FROM && state.ticks() < ROLL_SAFE_FROM + state.handling().rollSafe();
    }

    /** Whether the player can neither walk nor jump. */
    public static boolean isRooted(CombatState state) {
        return state.stance() == GUARDING || state.stance() == DOWNED || Attacks.isCharging(state) || Attacks.move(state) != null;
    }

    public static float speedMultiplier(CombatState state) {
        return state.stance() == SHEATHED ? 1 : isRooted(state) ? 0 : DRAWN_SPEED;
    }

    public static boolean canSprint(CombatState state) {
        return state.stance() == SHEATHED;
    }

    /** In the hand, not on the back. Someone who rolls or falls keeps it where it was. */
    public static boolean isWeaponOut(CombatState state) {
        return switch (state.stance()) {
            case SHEATHED -> false;
            case ROLLING, DOWNED -> state.armed();
            default -> true;
        };
    }

    public static boolean canUseItems(CombatState state) {
        return state.stance() == SHEATHED;
    }
}
