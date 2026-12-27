package dev.wyverncraft.combat.rules;

/** How a guard takes a blow. A reaction decides the stamina it costs and the part of the blow that goes through. */
public enum GuardReaction {
    WEAK(10, 0), MEDIUM(25, 0.1f), STRONG(40, 0.2f);

    public final float cost, through;

    GuardReaction(float cost, float through) {
        this.cost = cost;
        this.through = through;
    }

    /**
     * Raising the guard at the last moment turns any blow into a weak one.
     *
     * @param firm the attack still imposes a medium reaction
     */
    public GuardReaction perfected(boolean firm) {
        return this == WEAK || !firm ? WEAK : MEDIUM;
    }
}
