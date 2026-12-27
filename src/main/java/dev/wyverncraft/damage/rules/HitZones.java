package dev.wyverncraft.damage.rules;

import java.util.Map;

/**
 * What a body part lets through, from 0 (nothing) to 100, for each kind of damage. 50 is an ordinary body.
 * Physical types left out count as {@link #ORDINARY}, elements left out as 0.
 */
public record HitZones(Map<PhysicalType, Float> physical, Map<Element, Float> elements) {
    public static final float ORDINARY = 50, WEAK_FROM = 60, HARD_BELOW = 40;
    private static final float ORDINARY_ELEMENT = 15;

    /** For creatures that nobody described: those of the game and of other mods. */
    public static final HitZones DEFAULT = new HitZones(Map.of(), Map.of(Element.FIRE, ORDINARY_ELEMENT,
            Element.WATER, ORDINARY_ELEMENT, Element.THUNDER, ORDINARY_ELEMENT, Element.ICE, ORDINARY_ELEMENT,
            Element.VOID, ORDINARY_ELEMENT));

    public HitZones {
        physical = Map.copyOf(physical);
        elements = Map.copyOf(elements);
    }

    public float of(PhysicalType type) {
        return Math.clamp(physical.getOrDefault(type, ORDINARY), 0, 100);
    }

    public float of(Element element) {
        return Math.clamp(elements.getOrDefault(element, 0f), 0, 100);
    }
}
