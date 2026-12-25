package dev.traque.combat.rules;

/**
 * What the player asks for. PRIMARY and SECONDARY name mouse buttons: which move comes out depends on the
 * current state. RELEASE lets go of the charge.
 */
public enum CombatAction { DRAW, SHEATHE, ROLL, PRIMARY, RELEASE, SECONDARY }
