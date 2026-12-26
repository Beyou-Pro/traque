package dev.traque.damage.rules;

/**
 * @param raw  physical strength, 100 for a first weapon
 * @param type of the blade; blows of the shoulder and the foot have their own
 */
public record WeaponStats(float raw, PhysicalType type) {}
