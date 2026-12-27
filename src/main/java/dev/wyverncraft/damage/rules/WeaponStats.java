package dev.wyverncraft.damage.rules;

import java.util.Optional;

/**
 * @param raw      physical strength, 100 for a first weapon
 * @param type     of the blade; blows of the shoulder and the foot have their own
 * @param element  empty for most weapons
 * @param affinity chance of a critical hit in percent, or of a feeble one when negative
 */
public record WeaponStats(float raw, PhysicalType type, Optional<Charge> element, float affinity) {
    /** @param value as shown to players, ten times what an attack of coefficient 1 does on a zone of 100 */
    public record Charge(Element type, float value) {}

    /** The same weapon, with this many times its raw strength. */
    public WeaponStats times(float factor) {
        return new WeaponStats(raw * factor, type, element, affinity);
    }
}
