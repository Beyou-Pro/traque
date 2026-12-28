package dev.wyverncraft.combat.rules;

import dev.wyverncraft.api.AddonApi;

/**
 * What the player asks for. PRIMARY, SECONDARY and BOTH name mouse buttons: which move comes out depends on the
 * weapon and on the current state. RELEASE lets go of the charge, LOWER lets go of the guard.
 */
@AddonApi
public enum CombatAction { DRAW, SHEATHE, ROLL, PRIMARY, RELEASE, SECONDARY, BOTH, GUARD, LOWER }
