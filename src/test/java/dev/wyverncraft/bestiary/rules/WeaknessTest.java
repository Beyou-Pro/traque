package dev.wyverncraft.bestiary.rules;

import dev.wyverncraft.damage.rules.Element;
import dev.wyverncraft.damage.rules.HitZones;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class WeaknessTest {
    @Test
    void thePartThatFearsItTheMostCounts() {
        var head = new HitZones(Map.of(), Map.of(Element.ICE, 30f, Element.WATER, 20f, Element.FIRE, 5f));
        var body = new HitZones(Map.of(), Map.of(Element.ICE, 10f, Element.VOID, 15f));
        var parts = List.of(body, head);
        assertEquals(3, Weakness.stars(parts, Element.ICE));
        assertEquals(2, Weakness.stars(parts, Element.WATER));
        assertEquals(2, Weakness.stars(parts, Element.VOID));
        assertEquals(1, Weakness.stars(parts, Element.FIRE));
        assertEquals(0, Weakness.stars(parts, Element.THUNDER));
    }
}
