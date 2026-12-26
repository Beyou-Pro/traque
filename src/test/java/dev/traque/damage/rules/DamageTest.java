package dev.traque.damage.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Optional;

import static dev.traque.damage.rules.PhysicalType.CRUSHING;
import static dev.traque.damage.rules.PhysicalType.SEVERING;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageTest {
    private static final WeaponStats EMBER = new WeaponStats(90, SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 300)));
    private static final Blow MOUNTAINFALL = new Blow(SEVERING, 1.5f, 1.9f);

    private static HitZones zones(float severing, float fire) {
        return new HitZones(Map.of(SEVERING, severing), Map.of(Element.FIRE, fire));
    }

    /** The mountainfall of the ember greatsword on each part of the sparring dummy. */
    @ParameterizedTest
    @CsvSource({"75, 30, 101.3, 17.1, 118.4", "50, 20, 67.5, 11.4, 78.9", "30, 5, 40.5, 2.9, 43.4"})
    void workedExamples(float severing, float fire, float physical, float elemental, float total) {
        var damage = Damage.of(EMBER, MOUNTAINFALL, zones(severing, fire));
        assertEquals(new Damage(physical, elemental), damage);
        assertEquals(total, damage.total());
    }

    /** 33 x 0.33 x 0.33 = 3.5937: rounding on the way would end elsewhere. */
    @Test
    void roundedOnce() {
        var weapon = new WeaponStats(33, SEVERING, Optional.empty());
        assertEquals(3.6f, Damage.of(weapon, new Blow(SEVERING, 0.33f, 0), zones(33, 0)).total());
    }

    @Test
    void zonesStayBetweenNothingAndEverything() {
        assertEquals(135, Damage.of(EMBER, MOUNTAINFALL, zones(500, -5)).total());
        assertEquals(57, Damage.of(EMBER, MOUNTAINFALL, zones(-5, 500)).total());
        assertEquals(0, Damage.of(EMBER, MOUNTAINFALL, zones(0, 0)).total());
    }

    @Test
    void whatIsNotDescribedIsOrdinary() {
        var empty = new HitZones(Map.of(), Map.of());
        assertEquals(50, empty.of(CRUSHING));
        assertEquals(0, empty.of(Element.ICE));
        for (Element element : Element.values()) {
            assertEquals(15, HitZones.DEFAULT.of(element));
        }
    }

    @Test
    void noElementWithoutTheBlade() {
        assertEquals(new Damage(4.5f, 0), Damage.of(EMBER, new Blow(CRUSHING, 0.1f, 0), HitZones.DEFAULT));
    }
}
