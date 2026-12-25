package dev.traque.combat.rules;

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

    private static final float REGEN_PER_TICK = MAX_STAMINA / 80;

    private CombatRules() {}

    /** The state after the action, or the same instance when the action is refused. */
    public static CombatState tryStart(CombatState state, CombatAction action) {
        Stance stance = state.stance();
        float stamina = state.stamina();
        return switch (action) {
            case DRAW -> stance == Stance.SHEATHED
                    ? new CombatState(Stance.DRAWING, 0, stamina, true) : state;
            case SHEATHE -> stance == Stance.DRAWN
                    ? new CombatState(Stance.SHEATHING, 0, stamina, false) : state;
            case ROLL -> canRoll(state)
                    // Rolling out of SHEATHING cancels it, so the weapon stays out.
                    ? new CombatState(Stance.ROLLING, 0, stamina - ROLL_COST, stance != Stance.SHEATHED) : state;
        };
    }

    private static boolean canRoll(CombatState state) {
        return state.stance() != Stance.DRAWING && state.stance() != Stance.ROLLING && state.stamina() >= ROLL_COST;
    }

    /** The state one tick later. */
    public static CombatState tick(CombatState state) {
        float stamina = state.stance() == Stance.ROLLING
                ? state.stamina() : Math.min(MAX_STAMINA, state.stamina() + REGEN_PER_TICK);
        int ticks = state.ticks() + 1;
        if (ticks >= duration(state.stance())) {
            return new CombatState(state.armed() ? Stance.DRAWN : Stance.SHEATHED, 0, stamina, state.armed());
        }
        return new CombatState(state.stance(), ticks, stamina, state.armed());
    }

    private static int duration(Stance stance) {
        return switch (stance) {
            case DRAWING -> DRAW_TICKS;
            case SHEATHING -> SHEATHE_TICKS;
            case ROLLING -> ROLL_TICKS;
            case SHEATHED, DRAWN -> Integer.MAX_VALUE;
        };
    }

    public static boolean isInvulnerable(CombatState state) {
        return state.stance() == Stance.ROLLING
                && state.ticks() >= ROLL_SAFE_FROM && state.ticks() <= ROLL_SAFE_TO;
    }

    public static float speedMultiplier(CombatState state) {
        return state.stance() == Stance.SHEATHED ? 1 : DRAWN_SPEED;
    }

    public static boolean canSprint(CombatState state) {
        return state.stance() == Stance.SHEATHED;
    }

    public static boolean canUseItems(CombatState state) {
        return state.stance() == Stance.SHEATHED;
    }
}
