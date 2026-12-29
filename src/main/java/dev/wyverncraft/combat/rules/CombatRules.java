package dev.wyverncraft.combat.rules;

import static dev.wyverncraft.combat.rules.Stance.*;

/** What is the same with every weapon. Pure rules: no Minecraft class here, so they can be tested alone. */
public final class CombatRules {
    public static final int DRAW_TICKS = 8;
    public static final int SHEATHE_TICKS = 16;
    public static final int ROLL_TICKS = 12;
    public static final int ROLL_SAFE_FROM = 2;
    public static final int ROLL_SAFE_TICKS = 5;
    public static final float ROLL_COST = 25;
    public static final float DRAWN_SPEED = 0.6f;

    /** A move this young still becomes the one of both mouse buttons when the second follows the first. */
    public static final int BOTH_TICKS = 3;

    /** Time after having drawn the weapon during which an attack still counts as part of it. */
    public static final int FRESH_TICKS = 10;

    /** The guard cannot be lowered sooner, so tapping the key is not a way to always guard perfectly. */
    public static final int GUARD_MIN_TICKS = 10;
    /** A blow blocked before this tick is a perfect guard. */
    public static final int PERFECT_GUARD_TICKS = 5;
    /** Time given by a perfect guard to answer it. */
    public static final int OPENING_TICKS = 40;
    /** Half of the 120 degrees covered by the guard. */
    public static final double GUARD_HALF_ANGLE = 60;
    /** The shoulder takes this part of a blow, without being pushed back. */
    public static final float BRACED_DAMAGE = 0.5f;

    /** On the ground from DOWNED_LANDS on, getting up from DOWNED_RISES on. */
    public static final int DOWNED_TICKS = 44, DOWNED_LANDS = 10, DOWNED_RISES = 26;

    private CombatRules() {}

    /** For somebody without skills, whose weapon is out. */
    public static CombatState tryStart(CombatState state, CombatAction action) {
        return tryStart(state, action, Handling.NORMAL, state.moves());
    }

    /**
     * The state after the action of somebody who stands still, or the same instance when the action is refused.
     *
     * @param handling of this player, for the whole move that begins
     * @param weapon   what the weapon to draw can do. One already out keeps the moves it was drawn with.
     */
    public static CombatState tryStart(CombatState state, CombatAction action, Handling handling, Moveset weapon) {
        return tryStart(state, action, handling, weapon, Footing.STANDING);
    }

    public static CombatState tryStart(CombatState state, CombatAction action, Handling handling, Moveset weapon, Footing footing) {
        CombatState next = start(state, action, handling.rollCost(), weapon, footing);
        return next == state ? state : next.withHandling(handling);
    }

    private static CombatState start(CombatState state, CombatAction action, float rollCost, Moveset weapon, Footing footing) {
        Stance stance = state.stance();
        boolean free = stance == DRAWN || canFollow(state);
        return switch (action) {
            case DRAW -> stance == SHEATHED ? state.withMoves(weapon).enter(DRAWING, true).withFresh(true) : state;
            case SHEATHE -> stance == DRAWN ? state.enter(SHEATHING, false) : state;
            case ROLL -> state.stamina().current() >= rollCost
                    && (free || stance == SHEATHED || stance == SHEATHING || stance == GUARDING || stance == CHARGING)
                    // Rolling out of SHEATHING cancels it, so the weapon stays out.
                    ? state.enter(ROLLING, stance != SHEATHED).withStamina(state.stamina().spend(rollCost)) : state;
            case PRIMARY, SECONDARY, BOTH, SPECIAL, SLIDE, FOCUS -> press(state, action, free, footing);
            case RELEASE -> stance == CHARGING ? strike(state, state.ticks(), footing) : state;
            case GUARD -> free && state.moves().guards() && !state.moves().isClosed(state.move()) ? state.enter(GUARDING, true).withOpening(state.opening()) : state;
            case LOWER -> stance == GUARDING && state.ticks() >= GUARD_MIN_TICKS ? state.enter(DRAWN, true).withOpening(state.opening()) : state;
        };
    }

    /** What a button does from here is up to the weapon. */
    private static CombatState press(CombatState state, CombatAction button, boolean free, Footing footing) {
        Moveset moves = state.moves();
        Stance stance = state.stance();
        if (stance == CHARGING && !state.power() && moves.power() != null && moves.power().button() == button) {
            return state.withPower(true);
        }
        String next = state.opening() > 0 && (free || stance == GUARDING) ? moves.afterPerfectGuard(button) : null;
        if (next == null) {
            next = stance == GUARDING ? moves.whileGuarding(button) : stance == CHARGING || free ? moves.after(button, state, footing) : null;
        }
        if (next != null) {
            // Sliding goes on with the same charge.
            return button == CombatAction.SLIDE ? state.begin(next).at(state.ticks()) : state.begin(next);
        }
        if (stance == ATTACKING && moves.isClosed(state.move())) {
            return state;
        }
        // The other button followed the first one: still the same press.
        boolean both = button == CombatAction.BOTH && state.ticks() <= BOTH_TICKS && state.charge() == 0 && moves.isSingle(state.move());
        next = free || both ? moves.start(button, state, footing) : null;
        return next == null ? state : state.begin(next).withFresh(isFresh(state));
    }

    /** Whether the attack that starts from here is the first one since the weapon was drawn. */
    static boolean isFresh(CombatState state) {
        return state.fresh() && !canFollow(state) && (state.stance() != DRAWN || state.ticks() <= FRESH_TICKS);
    }

    /** Whether the current attack is far enough to be cut short by another action. */
    public static boolean canFollow(CombatState state) {
        Attack attack = state.attack();
        return attack != null && state.ticks() >= attack.move().cancelFrom();
    }

    /** The blow that ends a charge. */
    private static CombatState strike(CombatState state, int chargedTicks, Footing footing) {
        int level = state.chargeLevel(chargedTicks);
        return state.begin(Moveset.release(state, level, footing)).withCharge(level).withFresh(state.fresh());
    }

    /** The slope ends: the charge goes on at the same level. */
    public static CombatState stopSliding(CombatState state) {
        return state.isSliding() && !state.held().landing().isEmpty() ? state.begin(state.held().landing()).at(state.ticks()) : state;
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
        return tick(state, refill, Footing.STANDING);
    }

    public static CombatState tick(CombatState state, float refill, Footing footing) {
        float tiring = state.isCharging() ? state.held().stamina() : 0;
        CombatState later = state.withStamina(tiring > 0 ? state.stamina().spend(tiring)
                : state.stamina().tick(state.stance() == GUARDING || state.isCharging(), refill));
        int ticks = state.ticks() + 1;
        boolean seizes = state.attack() != null && state.attack().focus() == Attack.Focus.SEIZES;
        if (seizes && state.landed() && ticks >= state.attack().move().cancelFrom()) {
            return later.begin(state.attack().flow().then());
        }
        if (ticks >= duration(state) || tiring > 0 && later.stamina().current() <= 0) {
            String then = state.attack() == null || seizes ? "" : state.attack().flow().then();
            return state.isCharging() ? strike(later, ticks, footing) : !then.isEmpty() ? later.begin(then)
                    : later.enter(state.armed() ? DRAWN : SHEATHED, state.armed()).withFresh(state.stance() == DRAWING);
        }
        return later.at(ticks).withOpening(Math.max(0, state.opening() - 1));
    }

    private static int duration(CombatState state) {
        return switch (state.stance()) {
            case DRAWING -> DRAW_TICKS;
            case SHEATHING -> state.handling().sheatheTicks();
            case ROLLING -> ROLL_TICKS;
            case DOWNED -> state.handling().downedTicks();
            case CHARGING -> state.held().hold().released();
            case ATTACKING -> state.attack().move().ticks();
            case SHEATHED, DRAWN, GUARDING -> Integer.MAX_VALUE;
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
            return new Block(state.withStamina(left).withOpening(OPENING_TICKS).withHandling(Handling.NORMAL), true, true);
        }
        return cost > state.stamina().current() ? new Block(state.withStamina(left).enter(DRAWN, true), false, false)
                : new Block(state.withStamina(left), true, false);
    }

    /** For somebody without skills. */
    public static CombatState knockDown(CombatState state) {
        return knockDown(state, Handling.NORMAL);
    }

    /** A heavy blow throws the hunter to the ground. The weapon stays where it was. */
    public static CombatState knockDown(CombatState state, Handling handling) {
        return state.enter(DOWNED, state.armed()).withHandling(handling);
    }

    /** Blocks a thrown hunter flies during this tick. The slide on the ground makes the rest of the three blocks. */
    public static double thrown(int ticks) {
        return ticks < DOWNED_LANDS ? 0.27 : 0;
    }

    /** Whether an attack is in the part that takes blows without flinching. */
    public static boolean isBraced(CombatState state) {
        Attack attack = state.attack();
        return attack != null && state.ticks() <= attack.bracedTo();
    }

    public static boolean isInvulnerable(CombatState state) {
        return state.stance() == DOWNED
                || state.stance() == ROLLING && state.ticks() >= ROLL_SAFE_FROM && state.ticks() < ROLL_SAFE_FROM + state.handling().rollSafe();
    }

    /** Whether the player can neither walk nor jump. */
    public static boolean isRooted(CombatState state) {
        return state.stance() == GUARDING || state.stance() == DOWNED || state.stance() == ATTACKING
                || state.isCharging() && state.held().speed() == 0;
    }

    public static float speedMultiplier(CombatState state) {
        return state.stance() == SHEATHED ? 1 : isRooted(state) ? 0 : state.isCharging() ? state.held().speed() : DRAWN_SPEED;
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
