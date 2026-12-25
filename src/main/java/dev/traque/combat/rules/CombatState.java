package dev.traque.combat.rules;

/**
 * @param ticks   ticks already spent in the current stance
 * @param stamina from 0 to {@link CombatRules#MAX_STAMINA}
 * @param armed   whether the weapon is out once the current stance ends
 */
public record CombatState(Stance stance, int ticks, float stamina, boolean armed) {
    public static final CombatState INITIAL = new CombatState(Stance.SHEATHED, 0, CombatRules.MAX_STAMINA, false);
}
