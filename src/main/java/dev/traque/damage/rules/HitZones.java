package dev.traque.damage.rules;

import java.util.Map;

/**
 * What a body part lets through, from 0 (nothing) to 100, for each kind of damage. 50 is an ordinary body.
 * Physical types left out count as {@link #ORDINARY}.
 */
public record HitZones(Map<PhysicalType, Float> physical) {
    public static final float ORDINARY = 50, WEAK_FROM = 60, HARD_BELOW = 40;

    /** For creatures that nobody described: those of the game and of other mods. */
    public static final HitZones DEFAULT = new HitZones(Map.of());

    public HitZones {
        physical = Map.copyOf(physical);
    }

    public float of(PhysicalType type) {
        return Math.clamp(physical.getOrDefault(type, ORDINARY), 0, 100);
    }
}
