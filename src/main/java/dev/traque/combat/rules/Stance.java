package dev.traque.combat.rules;

/** What the player is doing with the weapon. Exactly one at a time. */
public enum Stance {
    SHEATHED, DRAWING, DRAWN, SHEATHING, ROLLING, CHARGING, CLEAVING, SWEEPING, TACKLING, LEAPING, RISING, GUARDING, KICKING,
    /** Charging the upswing, as CHARGING does for the cleaves. */
    COILING
}
