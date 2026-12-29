package dev.wyverncraft.combat.rules;

import dev.wyverncraft.damage.rules.PhysicalType;

import static dev.wyverncraft.combat.rules.BladePath.falling;
import static dev.wyverncraft.combat.rules.BladePath.level;
import static dev.wyverncraft.combat.rules.BladePath.low;
import static dev.wyverncraft.combat.rules.BladePath.pushed;
import static dev.wyverncraft.combat.rules.BladePath.rising;
import static dev.wyverncraft.combat.rules.BladePath.through;
import static dev.wyverncraft.combat.rules.CombatAction.BOTH;
import static dev.wyverncraft.combat.rules.CombatAction.FOCUS;
import static dev.wyverncraft.combat.rules.CombatAction.PRIMARY;
import static dev.wyverncraft.combat.rules.CombatAction.SECONDARY;

/** Every number of the greatsword, and what follows what. */
public final class GreatswordMoves {
    private static final Hold HOLD = new Hold(12, 3, 12, 70);
    private static final Attack TACKLE = Attack.body(new Move(18, 3, 7, 10), pushed(0.5, 1.1, 0, 1.2), PhysicalType.CRUSHING, 10)
            .advance(1, 6, 0.25).bracedTo(10);

    /** Up from the ground, over the shoulder against the beast, then down: where tools/make_animations.py shows the blade, by tick. */
    private static final BladePath FOCUS_FINISH = through(at(4, 0, 0.8, 0.6, 1.5, 0, 1.2), at(5, 0, 1.05, 0.65, 1.1, 0.95, 2.1), at(5.5, 0, 1.4, 0.6, 0.3, 2.4, 2.1),
            at(6, -0.1, 1.8, 0.15, 0, 3.6, 0.05), at(12, -0.05, 1.8, 0.35, -0.6, 3.45, -0.15), at(22, 0.1, 1.8, 0.4, -1, 3.1, -0.2),
            at(39, 0.1, 1.85, 0.2, -0.95, 3, -0.7), at(41, 0, 1.6, 0.65, -0.2, 3.25, 1.45), at(42, -0.05, 1, 1, 0, 1.45, 2.75), at(43, 0, 0.6, 1, 0.6, 0.4, 2.7));

    private static BladePath.Key at(double tick, double hiltX, double hiltY, double hiltZ, double tipX, double tipY, double tipZ) {
        return new BladePath.Key(tick, new BladePath.Blade(hiltX, hiltY, hiltZ, tipX, tipY, tipZ));
    }

    public static final Moveset MOVES = Moveset.builder()
            // Three cleaves in a row, each with its charge.
            .charge("charge", PRIMARY, HOLD, "cleave")
            .attack("cleave", Attack.blade(new Move(26, 5, 8, 14), falling(), 20, 32, 48, 72))
            .charge("heavy_charge", PRIMARY, HOLD, "heavy_cleave")
            .attack("heavy_cleave", Attack.blade(new Move(30, 7, 10, 18), falling(), 24, 40, 60, 88).advance(2, 5, 0.15))
            .charge("last_charge", PRIMARY, HOLD, "mountainfall")
            .attack("mountainfall", Attack.blade(new Move(48, 17, 20, 34), falling(), 36, 64, 100, 150).advance(9, 14, 0.2).push(0.5))
            .start(PRIMARY, "charge")
            .after("cleave", PRIMARY, "heavy_charge")
            .after("heavy_cleave", PRIMARY, "last_charge")

            // Three quick moves in a row.
            .attack("sweep", Attack.blade(new Move(18, 4, 8, 11), level(80), 14))
            .attack("tackle", TACKLE)
            .attack("bound", Attack.blade(new Move(26, 7, 11, 17), level(100), 30).advance(2, 8, 0.36))
            .start(SECONDARY, "sweep")
            .after("sweep", SECONDARY, "tackle")
            .after("tackle", SECONDARY, "bound")

            // The tackle out of a charge moves the cleaves one step further: the late one leads to the last of them.
            .attack("late_tackle", TACKLE)
            .after("charge", SECONDARY, "tackle")
            .after("heavy_charge", SECONDARY, "late_tackle")
            .after("last_charge", SECONDARY, "late_tackle")
            .after("tackle", PRIMARY, "heavy_charge")
            .after("late_tackle", PRIMARY, "last_charge")
            .after("late_tackle", SECONDARY, "bound")

            .charge("upswing_charge", BOTH, HOLD, "upswing")
            .attack("upswing", Attack.blade(new Move(24, 6, 10, 15), rising(), 24, 38, 56, 84))
            .start(BOTH, "upswing_charge")

            // A small low sweep. When it seizes a wound, the big attack goes on from its tick 23 and bursts it: only a roll leaves that one.
            .attack("focus_strike", Attack.blade(new Move(34, 12, 16, 23), low(100), 20).flow(new Attack.Flow(0, 4, 0, "focus_finish"))
                    .focus(Attack.Focus.SEIZES))
            .attack("focus_finish", Attack.blade(new Move(57, 4, 43, 0), FOCUS_FINISH, 60).advance(8, 21, 0.1).push(0.5)
                    .flow(new Attack.Flow(5, 0, 0, ""))
                    .focus(Attack.Focus.BURSTS))
            .start(FOCUS, "focus_strike")
            .closed("focus_finish")

            .guard()
            .attack("kick", Attack.body(new Move(14, 4, 6, 9), pushed(0.3, 0.9, 0.4, 1.5), PhysicalType.CRUSHING, 4).push(0.4))
            .whileGuarding(PRIMARY, "kick")
            .afterPerfectGuard(PRIMARY, "last_charge")
            .build();

    private GreatswordMoves() {}
}
