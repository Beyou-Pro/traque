package dev.traque.damage.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Map;

import static dev.traque.damage.rules.PhysicalType.CRUSHING;
import static dev.traque.damage.rules.PhysicalType.SEVERING;
import static org.junit.jupiter.api.Assertions.assertEquals;

class DamageTest {
    private static final WeaponStats WEAPON = new WeaponStats(90, SEVERING);
    private static final Blow MOUNTAINFALL = new Blow(SEVERING, 1.5f);

    private static HitZones zones(float severing) {
        return new HitZones(Map.of(SEVERING, severing));
    }

    /** A mountainfall on each part of the sparring dummy. */
    @ParameterizedTest
    @CsvSource({"75, 101.3", "50, 67.5", "30, 40.5"})
    void workedExamples(float severing, float total) {
        assertEquals(total, Damage.of(WEAPON, MOUNTAINFALL, zones(severing)).total());
    }

    /** 33 x 0.33 x 0.33 = 3.5937: rounding on the way would end elsewhere. */
    @Test
    void roundedOnce() {
        assertEquals(3.6f, Damage.of(new WeaponStats(33, SEVERING), new Blow(SEVERING, 0.33f), zones(33)).total());
    }

    @Test
    void zonesStayBetweenNothingAndEverything() {
        assertEquals(135, Damage.of(WEAPON, MOUNTAINFALL, zones(500)).total());
        assertEquals(0, Damage.of(WEAPON, MOUNTAINFALL, zones(-5)).total());
    }

    @Test
    void whatIsNotDescribedIsOrdinary() {
        assertEquals(50, new HitZones(Map.of()).of(CRUSHING));
    }
}
