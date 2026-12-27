package dev.wyverncraft.damage.rules;

/**
 * What a blow does to a body part, before what the creature itself changes.
 * The only place where the formula is written.
 */
public record Damage(float physical, float elemental, Critical critical) {
    private static final float ELEMENT_SCALE = 10;

    /** For somebody without skills. */
    public static Damage of(WeaponStats weapon, Sharpness sharpness, Blow blow, HitZones zones, Critical critical) {
        return of(weapon, sharpness, blow, zones, critical, 0, 0);
    }

    /**
     * @param criticalBonus   what skills add to the physical part of a critical hit
     * @param criticalElement the same for its elemental part
     */
    public static Damage of(WeaponStats weapon, Sharpness sharpness, Blow blow, HitZones zones, Critical critical, float criticalBonus,
                            float criticalElement) {
        double physical = (double) weapon.raw() * weapon.scale().factor * blow.motion() * zones.of(blow.type()) / 100
                * (blow.usesBlade() ? sharpness.physical() : 1) * critical.physical(criticalBonus);
        double elemental = weapon.element().map(charge ->
                charge.value() / ELEMENT_SCALE * blow.element() * (double) zones.of(charge.type()) / 100 * sharpness.elemental()
                        * critical.elemental(criticalElement)).orElse(0.0);
        // Rounded once, at the end, to the tenth that players can read.
        return new Damage(tenth(physical), tenth(elemental), critical);
    }

    public float total() {
        return tenth((double) physical + elemental);
    }

    private static float tenth(double value) {
        // The factors are not exact: 7 x 1.05 comes out just below 7.35.
        return Math.round(Math.max(0, value) * 10 + 1e-3) / 10f;
    }
}
