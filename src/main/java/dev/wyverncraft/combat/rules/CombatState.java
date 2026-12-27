package dev.wyverncraft.combat.rules;

/**
 * @param ticks   ticks already spent in the current stance
 * @param stamina from 0 to {@link CombatRules#MAX_STAMINA}
 * @param armed   whether the weapon is out once the current stance ends
 * @param charge  charge level carried by the current cleave or upswing, from 0 to 3; 0 in every other stance
 * @param combo   step of the cleave being charged or struck, from 0 to 2. While TACKLING, step of the next one.
 * @param opening ticks left to answer a perfect guard with the last cleave; only while GUARDING or DRAWN
 */
public record CombatState(Stance stance, int ticks, float stamina, boolean armed, int charge, int combo, int opening) {
    public static final CombatState INITIAL = new CombatState(Stance.SHEATHED, 0, CombatRules.MAX_STAMINA, false);

    public CombatState(Stance stance, int ticks, float stamina, boolean armed) {
        this(stance, ticks, stamina, armed, 0, 0, 0);
    }

    public CombatState withStamina(float value) {
        return new CombatState(stance, ticks, value, armed, charge, combo, opening);
    }
}
