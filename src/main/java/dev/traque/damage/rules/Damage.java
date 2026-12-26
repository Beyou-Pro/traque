package dev.traque.damage.rules;

/**
 * What a blow does to a body part, before what the creature itself changes.
 * The only place where the formula is written.
 */
public record Damage(float physical, float elemental) {
    private static final float ELEMENT_SCALE = 10;

    public static Damage of(WeaponStats weapon, Blow blow, HitZones zones) {
        double physical = (double) weapon.raw() * blow.motion() * zones.of(blow.type()) / 100;
        double elemental = weapon.element().map(charge ->
                charge.value() / ELEMENT_SCALE * blow.element() * (double) zones.of(charge.type()) / 100).orElse(0.0);
        // Rounded once, at the end, to the tenth that players can read.
        return new Damage(tenth(physical), tenth(elemental));
    }

    public float total() {
        return tenth((double) physical + elemental);
    }

    private static float tenth(double value) {
        return Math.round(Math.max(0, value) * 10) / 10f;
    }
}
