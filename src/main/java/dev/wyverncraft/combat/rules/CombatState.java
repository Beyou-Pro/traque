package dev.wyverncraft.combat.rules;

import org.jetbrains.annotations.Nullable;

/**
 * @param ticks    ticks already spent in the current stance
 * @param armed    whether the weapon is out once the current stance ends
 * @param moves    of the weapon since it was drawn, {@link Moveset#NONE} while it stays on the back
 * @param move     name of the attack or of the charge, empty in every other stance
 * @param charge   charge level carried by the current attack, 0 in every other stance
 * @param opening  ticks left to answer a perfect guard; only while GUARDING or DRAWN
 * @param fresh    whether the weapon has just been drawn, or this attack is the first one since
 * @param handling how the skills change the current stance
 * @param landed   whether the current attack has hurt somebody, or taken hold of a wound if it is there for that
 * @param power    whether the hunter carries the {@link Moveset.Power} of the weapon
 */
public record CombatState(Stance stance, int ticks, Stamina stamina, boolean armed, Moveset moves, String move, int charge, int opening, boolean fresh,
                          Handling handling, boolean landed, boolean power) {
    public static final CombatState INITIAL = new CombatState(Stance.SHEATHED, 0, Stamina.FULL, false, Moveset.NONE, "", 0, 0, false, Handling.NORMAL);

    public CombatState(Stance stance, int ticks, Stamina stamina, boolean armed, Moveset moves, String move, int charge, int opening, boolean fresh,
                       Handling handling) {
        this(stance, ticks, stamina, armed, moves, move, charge, opening, fresh, handling, false, false);
    }

    public CombatState {
        if (stance == Stance.ATTACKING ? moves.attack(move) == null : stance == Stance.CHARGING ? moves.charge(move) == null : !move.isEmpty()) {
            throw new IllegalArgumentException("Not a move while " + stance + ": \"" + move + "\" of " + moves);
        }
    }

    /** The attack being made, or null outside an attack. */
    @Nullable
    public Attack attack() {
        return stance == Stance.ATTACKING ? moves.attack(move) : null;
    }

    /** The charge being held, or null. */
    @Nullable
    public Moveset.Charge held() {
        return stance == Stance.CHARGING ? moves.charge(move) : null;
    }

    public boolean isCharging() {
        return stance == Stance.CHARGING;
    }

    /** Level of the charge being held, 0 without one. */
    public int chargeLevel() {
        return chargeLevel(ticks);
    }

    int chargeLevel(int ticks) {
        var held = held();
        return held == null ? 0 : held.hold().level(ticks, handling.chargeTime());
    }

    /** Whether the blade, the shoulder or the foot can hurt during this tick. */
    public boolean isHitting() {
        Attack attack = attack();
        return attack != null && attack.hits(ticks);
    }

    /** Whether both are the same stance, and the same move of it, at any moment. */
    public boolean isSameMove(CombatState other) {
        return stance == other.stance && move.equals(other.move);
    }

    public CombatState withStamina(Stamina value) {
        return new CombatState(stance, ticks, value, armed, moves, move, charge, opening, fresh, handling, landed, power);
    }

    /** At another moment of the same stance. */
    public CombatState at(int value) {
        return new CombatState(stance, value, stamina, armed, moves, move, charge, opening, fresh, handling, landed, power);
    }

    /** The current attack has hurt somebody. */
    public CombatState withLanded() {
        return new CombatState(stance, ticks, stamina, armed, moves, move, charge, opening, fresh, handling, true, power);
    }

    public CombatState withPower(boolean value) {
        return new CombatState(stance, ticks, stamina, armed, moves, move, charge, opening, fresh, handling, landed, value);
    }

    /** Whether it slides down a slope. */
    public boolean isSliding() {
        return isCharging() && held().slide() > 0;
    }

    /** Another stance begins. It keeps the stamina and the weapon, and forgets the rest. */
    CombatState enter(Stance next, boolean armed) {
        boolean keeps = power && armed && next != Stance.DOWNED;
        return new CombatState(next, 0, stamina, armed, next == Stance.SHEATHED ? Moveset.NONE : moves, "", 0, 0, false, Handling.NORMAL, false, keeps);
    }

    /** An attack or a charge begins. */
    CombatState begin(String next) {
        return new CombatState(moves.charge(next) != null ? Stance.CHARGING : Stance.ATTACKING, 0, stamina, true, moves, next, 0, 0, false, Handling.NORMAL,
                false, power);
    }

    CombatState withMoves(Moveset value) {
        return new CombatState(stance, ticks, stamina, armed, value, move, charge, opening, fresh, handling, landed, power);
    }

    CombatState withCharge(int value) {
        return new CombatState(stance, ticks, stamina, armed, moves, move, value, opening, fresh, handling, landed, power);
    }

    CombatState withHandling(Handling value) {
        return new CombatState(stance, ticks, stamina, armed, moves, move, charge, opening, fresh, value, landed, power);
    }

    CombatState withOpening(int value) {
        return new CombatState(stance, ticks, stamina, armed, moves, move, charge, value, fresh, handling, landed, power);
    }

    CombatState withFresh(boolean value) {
        return new CombatState(stance, ticks, stamina, armed, moves, move, charge, opening, value, handling, landed, power);
    }
}
