package dev.wyverncraft.damage.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;
import java.util.Optional;

import static dev.wyverncraft.damage.rules.PhysicalType.CRUSHING;
import static dev.wyverncraft.damage.rules.PhysicalType.SEVERING;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageTest {
    private static final WeaponStats EMBER = new WeaponStats(90, SEVERING, Optional.of(new WeaponStats.Charge(Element.FIRE, 300)), 0);
    private static final Blow MOUNTAINFALL = new Blow(SEVERING, 1.5f, 1.9f);

    private static HitZones zones(float severing, float fire) {
        return new HitZones(Map.of(SEVERING, severing), Map.of(Element.FIRE, fire));
    }

    /** Without any effect of the edge: physical damage is as it is at yellow, elemental damage at green. */
    private static Damage plain(WeaponStats weapon, Blow blow, HitZones zones, Critical critical) {
        return new Damage(Damage.of(weapon, Sharpness.YELLOW, blow, zones, critical).physical(),
                Damage.of(weapon, Sharpness.GREEN, blow, zones, critical).elemental(), critical);
    }

    /** The mountainfall of the ember greatsword on each part of the sparring dummy. */
    @ParameterizedTest
    @CsvSource({"75, 30, 101.3, 17.1, 118.4", "50, 20, 67.5, 11.4, 78.9", "30, 5, 40.5, 2.9, 43.4"})
    void workedExamples(float severing, float fire, float physical, float elemental, float total) {
        var damage = plain(EMBER, MOUNTAINFALL, zones(severing, fire), Critical.NONE);
        assertEquals(new Damage(physical, elemental, Critical.NONE), damage);
        assertEquals(total, damage.total());
    }

    @ParameterizedTest
    @CsvSource({"NONE, 67.5", "CRITICAL, 84.4", "FEEBLE, 50.6"})
    void criticalsOnlyChangeThePhysicalPart(Critical critical, float physical) {
        var damage = plain(EMBER, MOUNTAINFALL, zones(50, 20), critical);
        assertEquals(physical, damage.physical());
        assertEquals(11.4f, damage.elemental());
    }

    /** Attack 5 on the first weapon: the factor first, then the points. The element and the kind of weapon stay the same. */
    @Test
    void skillsAddToTheWeapon() {
        var weapon = new WeaponStats(100, SEVERING, Optional.empty(), -20).with(1.04f, 9, 1, 5);
        assertEquals(113, weapon.raw(), 1e-4);
        assertEquals(-15, weapon.affinity());
        assertEquals(113, plain(weapon, new Blow(SEVERING, 1, 0), zones(100, 0), Critical.NONE).total());
        assertEquals(EMBER, EMBER.with(1, 0, 1, 0).withElement(1, 0));
    }

    /** 33 x 0.33 x 0.33 = 3.5937: rounding on the way would end elsewhere. */
    @Test
    void roundedOnce() {
        var weapon = new WeaponStats(33, SEVERING, Optional.empty(), 0);
        assertEquals(3.6f, plain(weapon, new Blow(SEVERING, 0.33f, 0), zones(33, 0), Critical.NONE).total());
        assertEquals(4.5f, plain(weapon, new Blow(SEVERING, 0.33f, 0), zones(33, 0), Critical.CRITICAL).total());
    }

    @Test
    void zonesStayBetweenNothingAndEverything() {
        assertEquals(135, plain(EMBER, MOUNTAINFALL, zones(500, -5), Critical.NONE).total());
        assertEquals(57, plain(EMBER, MOUNTAINFALL, zones(-5, 500), Critical.NONE).total());
        assertEquals(0, plain(EMBER, MOUNTAINFALL, zones(0, 0), Critical.NONE).total());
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
        assertEquals(new Damage(4.5f, 0, Critical.NONE), plain(EMBER, new Blow(CRUSHING, 0.1f, 0), HitZones.DEFAULT, Critical.NONE));
    }

    @ParameterizedTest
    @CsvSource({
        "0, 0, NONE", "40, 0, CRITICAL", "40, 0.3999, CRITICAL", "40, 0.4001, NONE", "-40, 0.3999, FEEBLE", "-40, 0.4001, NONE",
        "100, 0.99999994, CRITICAL", "-100, 0.99999994, FEEBLE", "250, 0.99999994, CRITICAL", "-250, 0.5, FEEBLE",
    })
    void affinityIsAChance(float affinity, float roll, Critical expected) {
        assertEquals(expected, Critical.roll(affinity, roll));
    }
}
