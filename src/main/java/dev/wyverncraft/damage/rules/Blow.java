package dev.wyverncraft.damage.rules;

/**
 * One attack, whatever the weapon.
 *
 * @param motion  part of the raw strength it uses: 1.5 for 150 %
 * @param element part of the elemental value it uses, 0 when the blade does not touch
 */
public record Blow(PhysicalType type, float motion, float element) {
    /** The same one, stronger or weaker. */
    public Blow scaled(float factor) {
        return new Blow(type, motion * factor, element * factor);
    }

    /** The shoulder and the foot do not care about the edge. */
    public boolean usesBlade() {
        return element > 0;
    }
}
