package dev.wyverncraft.combat.rules;

/**
 * @param ticks    ticks already spent in the current stance
 * @param armed    whether the weapon is out once the current stance ends
 * @param charge   charge level carried by the current cleave or upswing, from 0 to 3; 0 in every other stance
 * @param combo    step of the cleave being charged or struck, from 0 to 2. While TACKLING, step of the next one.
 * @param opening  ticks left to answer a perfect guard with the last cleave; only while GUARDING or DRAWN
 * @param fresh    whether the weapon has just been drawn, or this attack is the first one since
 * @param handling how the skills change the current stance
 */
public record CombatState(Stance stance, int ticks, Stamina stamina, boolean armed, int charge, int combo, int opening, boolean fresh,
                          Handling handling) {
    public static final CombatState INITIAL = new CombatState(Stance.SHEATHED, 0, Stamina.FULL, false);

    /** Without skills. */
    public CombatState(Stance stance, int ticks, Stamina stamina, boolean armed, int charge, int combo, int opening) {
        this(stance, ticks, stamina, armed, charge, combo, opening, false, Handling.NORMAL);
    }

    public CombatState(Stance stance, int ticks, Stamina stamina, boolean armed) {
        this(stance, ticks, stamina, armed, 0, 0, 0);
    }

    public CombatState withStamina(Stamina value) {
        return new CombatState(stance, ticks, value, armed, charge, combo, opening, fresh, handling);
    }

    /** At another moment of the same stance. */
    public CombatState at(int value) {
        return new CombatState(stance, value, stamina, armed, charge, combo, opening, fresh, handling);
    }

    CombatState withHandling(Handling value) {
        return new CombatState(stance, ticks, stamina, armed, charge, combo, opening, fresh, value);
    }

    CombatState withOpening(int value) {
        return new CombatState(stance, ticks, stamina, armed, charge, combo, value, fresh, handling);
    }

    CombatState withFresh(boolean value) {
        return new CombatState(stance, ticks, stamina, armed, charge, combo, opening, value, handling);
    }
}
