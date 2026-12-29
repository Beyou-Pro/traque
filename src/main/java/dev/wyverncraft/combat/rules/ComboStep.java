package dev.wyverncraft.combat.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * Something the hunter can do next. Asked to {@link CombatRules} themselves, so it is right for any weapon, whatever its {@link Moveset}.
 *
 * @param button the one to press, or to let go
 * @param leads  the state it leads to
 * @param ready  whether it would begin at once, and not only once the current move is far enough
 */
public record ComboStep(CombatAction button, Way way, CombatState leads, boolean ready) {
    /** What to do with the button. {@link #KEEP}: hold it longer, for a higher level. */
    public enum Way { PRESS, HOLD, KEEP, RELEASE }

    private static final List<CombatAction> BUTTONS = List.of(CombatAction.PRIMARY, CombatAction.SECONDARY, CombatAction.BOTH, CombatAction.SPECIAL,
            CombatAction.GUARD, CombatAction.SLIDE, CombatAction.FOCUS);
    /** After the last tick of an attack that hurts, the server may still have to tell that it did. */
    private static final int NEWS_TICKS = 3;

    /** All of them. Until an attack has missed, it counts as one that lands. Nothing while the weapon is not in hand. */
    public static List<ComboStep> next(CombatState state, Footing footing) {
        return switch (state.stance()) {
            case SHEATHED, SHEATHING, DOWNED -> List.of();
            case DRAWING -> buttons(state.enter(Stance.DRAWN, true).withFresh(true), footing, false);
            case ROLLING -> state.armed() ? buttons(state.enter(Stance.DRAWN, true), footing, false) : List.of();
            case DRAWN, GUARDING -> buttons(state, footing, true);
            case CHARGING -> charging(state, footing);
            case ATTACKING -> attacking(state, footing);
        };
    }

    private static List<ComboStep> attacking(CombatState state, Footing footing) {
        Move move = state.attack().move();
        CombatState then = state.at(Math.max(state.ticks(), move.cancelFrom()));
        List<ComboStep> steps = buttons(state.ticks() <= move.hitsTo() + NEWS_TICKS ? then.withLanded() : then, footing, CombatRules.canFollow(state));
        // Nothing follows this one: what comes once it is over.
        return steps.isEmpty() ? buttons(state.enter(Stance.DRAWN, true), footing, false) : steps;
    }

    private static List<ComboStep> charging(CombatState state, Footing footing) {
        CombatAction button = state.held().button();
        List<ComboStep> steps = new ArrayList<>();
        steps.add(new ComboStep(button, Way.RELEASE, CombatRules.tryStart(state, CombatAction.RELEASE, state.handling(), state.moves(), footing), true));
        for (int ticks = state.ticks() + 1; ticks < state.held().hold().released(); ticks++) {
            if (state.chargeLevel(ticks) > state.chargeLevel()) {
                CombatState later = CombatRules.tryStart(state.at(ticks), CombatAction.RELEASE, state.handling(), state.moves(), footing);
                if (later.attack().motion().size() > 1 || !later.isSameMove(steps.getFirst().leads)) {
                    steps.add(new ComboStep(button, Way.KEEP, later, false));
                }
                break;
            }
        }
        steps.addAll(buttons(state, footing, true));
        return steps;
    }

    private static List<ComboStep> buttons(CombatState from, Footing footing, boolean ready) {
        List<ComboStep> steps = new ArrayList<>();
        for (CombatAction button : BUTTONS) {
            CombatState next = CombatRules.tryStart(from, button, from.handling(), from.moves(), footing);
            if (next != from) {
                boolean held = next.stance() == Stance.GUARDING || next.isCharging() && !from.isCharging();
                steps.add(new ComboStep(button, held ? Way.HOLD : Way.PRESS, next, ready));
            }
        }
        return steps;
    }

    /** Whether it only gathers the {@link Moveset.Power}, and the charge goes on. */
    public boolean isPower() {
        return leads.isCharging() && leads.power() && button == leads.moves().power().button();
    }
}
