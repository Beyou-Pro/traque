package dev.traque.damage.rules;

/**
 * What a blow does to a body part, before what the creature itself changes.
 * The only place where the formula is written.
 */
public record Damage(float total) {
    public static Damage of(WeaponStats weapon, Blow blow, HitZones zones) {
        // Rounded once, at the end, to the tenth that players can read.
        return new Damage(tenth((double) weapon.raw() * blow.motion() * zones.of(blow.type()) / 100));
    }

    private static float tenth(double value) {
        return Math.round(Math.max(0, value) * 10) / 10f;
    }
}
