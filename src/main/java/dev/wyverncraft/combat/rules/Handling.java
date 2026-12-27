package dev.wyverncraft.combat.rules;

/**
 * How the skills of a hunter change the moves. Read when a move begins and kept until it ends, so that the server, the hunter and
 * those who watch all count the same.
 *
 * @param rollCost     stamina that a roll takes
 * @param rollSafe     ticks of a roll during which nothing hurts
 * @param rollDistance factor of the length of a roll
 * @param chargeTime   factor of the time that each level of a charge takes
 * @param sheatheTicks to put the weapon away
 * @param downedTicks  on the ground, until the hunter stands again
 */
public record Handling(float rollCost, int rollSafe, float rollDistance, float chargeTime, int sheatheTicks, int downedTicks) {
    /** Without any skill. */
    public static final Handling NORMAL = new Handling(CombatRules.ROLL_COST, CombatRules.ROLL_SAFE_TICKS, 1, 1,
            CombatRules.SHEATHE_TICKS, CombatRules.DOWNED_TICKS);

    /** Charging tick at which this level is reached. */
    public int chargedAt(int level) {
        return (int) Math.ceil(level * Attacks.CHARGE_LEVEL_TICKS * chargeTime - 1e-3);
    }

    /** Moment of the usual fall that this one has reached. The fall itself keeps its pace, only what comes after it is shorter. */
    public float fall(float ticks) {
        return ticks <= CombatRules.DOWNED_LANDS ? ticks : CombatRules.DOWNED_LANDS + (ticks - CombatRules.DOWNED_LANDS) * risingPace();
    }

    /** How many times faster than usual a hunter gets up, once on the ground. */
    public float risingPace() {
        return (float) (CombatRules.DOWNED_TICKS - CombatRules.DOWNED_LANDS) / (downedTicks - CombatRules.DOWNED_LANDS);
    }
}
