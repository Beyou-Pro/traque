package dev.wyverncraft.combat.rules;

import java.util.List;

/** States of somebody with a greatsword. They are named after the stance, or after the attack or charge being made. */
final class States {
    static final List<String> ATTACKS = List.of("cleave", "heavy_cleave", "mountainfall", "sweep", "tackle", "late_tackle", "bound", "upswing", "kick",
            "focus_strike", "focus_finish"),
            CHARGES = List.of("charge", "heavy_charge", "last_charge", "upswing_charge"),
            CLEAVES = ATTACKS.subList(0, 3);

    private States() {}

    static CombatState state(String name, int ticks, float stamina, int charge, int opening) {
        return state(name, ticks, new Stamina(stamina), charge, opening);
    }

    static CombatState state(String name, int ticks, Stamina stamina, int charge, int opening) {
        boolean attack = ATTACKS.contains(name), move = attack || CHARGES.contains(name);
        Stance stance = attack ? Stance.ATTACKING : move ? Stance.CHARGING : Stance.valueOf(name);
        return new CombatState(stance, ticks, stamina, stance != Stance.SHEATHED && stance != Stance.SHEATHING, stance == Stance.SHEATHED ? Moveset.NONE : GreatswordMoves.MOVES, move ? name : "", charge,
                opening, false, Handling.NORMAL);
    }

    static CombatState state(String name, int ticks) {
        return state(name, ticks, 100, 0, 0);
    }

    static String name(CombatState state) {
        return state.move().isEmpty() ? state.stance().name() : state.move();
    }

    /** For somebody without skills, with a greatsword to draw. */
    static CombatState tryStart(CombatState state, CombatAction action) {
        return CombatRules.tryStart(state, action, Handling.NORMAL, GreatswordMoves.MOVES);
    }

    static CombatState ticks(CombatState state, int count) {
        for (int i = 0; i < count; i++) {
            state = CombatRules.tick(state);
        }
        return state;
    }
}
