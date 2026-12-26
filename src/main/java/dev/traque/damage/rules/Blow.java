package dev.traque.damage.rules;

/**
 * One attack, whatever the weapon.
 *
 * @param motion part of the raw strength it uses: 1.5 for 150 %
 */
public record Blow(PhysicalType type, float motion) {}
