package dev.wyverncraft.combat.rules;

/** What the player is doing with the weapon. Exactly one at a time, the same ones for every family of weapons. */
public enum Stance {
    SHEATHED, DRAWING, DRAWN, SHEATHING, ROLLING, GUARDING,
    /** Holding a {@link Moveset.Charge}. {@link CombatState#move} tells which one. */
    CHARGING,
    /** Making an {@link Attack}. {@link CombatState#move} tells which one. */
    ATTACKING,
    /** Thrown to the ground by a heavy blow, then getting up. The only stance that needs no weapon. */
    DOWNED
}
