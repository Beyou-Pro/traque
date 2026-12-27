package dev.wyverncraft.damage.rules;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static dev.wyverncraft.damage.rules.PhysicalType.CRUSHING;
import static dev.wyverncraft.damage.rules.PhysicalType.SEVERING;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class EdgeTest {
    /** Points lost, level, points left in it. The hunter's greatsword: 30 30 40 50. */
    @ParameterizedTest
    @CsvSource({"-5, GREEN, 50", "0, GREEN, 50", "49, GREEN, 1", "50, YELLOW, 40", "89, YELLOW, 1", "90, ORANGE, 30", "119, ORANGE, 1",
            "120, RED, 30", "149, RED, 1", "150, RED, 0", "9999, RED, 0"})
    void levelsOfTheHunter(int lost, Sharpness level, int left) {
        assertEquals(level, Edge.ORDINARY.level(lost));
        assertEquals(left, Edge.ORDINARY.leftInLevel(lost));
    }

    @ParameterizedTest
    @CsvSource({"0, WHITE, 30", "29, WHITE, 1", "30, BLUE, 30", "60, GREEN, 30", "90, YELLOW, 30", "120, ORANGE, 20", "140, RED, 20", "160, RED, 0"})
    void levelsOfTheKeenOne(int lost, Sharpness level, int left) {
        var edge = new Edge(List.of(20, 20, 30, 30, 30, 30));
        assertEquals(level, edge.level(lost));
        assertEquals(left, edge.leftInLevel(lost));
    }

    /** Levels without points are skipped. */
    @ParameterizedTest
    @CsvSource({"0, GREEN, 5", "4, GREEN, 1", "5, ORANGE, 10", "14, ORANGE, 1", "15, ORANGE, 0"})
    void emptyLevels(int lost, Sharpness level, int left) {
        var edge = new Edge(List.of(0, 10, 0, 5));
        assertEquals(level, edge.level(lost));
        assertEquals(left, edge.leftInLevel(lost));
    }

    @Test
    void wrongEdges() {
        for (List<Integer> wrong : List.of(List.<Integer>of(), List.of(0, 0), List.of(5, -1), List.of(1, 1, 1, 1, 1, 1, 1))) {
            assertThrows(IllegalArgumentException.class, () -> new Edge(wrong));
        }
    }

    @ParameterizedTest
    @CsvSource({"0, 2", "39.9, 2", "40, 1", "75, 1"})
    void hardPartsCostMore(float zone, int cost) {
        assertEquals(cost, Edge.cost(zone));
    }

    /** Raw 100 and element 1000, the whole of both, on zones of 100. */
    @ParameterizedTest
    @CsvSource({"RED, 50, 25", "ORANGE, 75, 50", "YELLOW, 100, 75", "GREEN, 105, 100", "BLUE, 120, 106.3", "WHITE, 132, 115"})
    void multiplier(Sharpness level, float physical, float elemental) {
        var weapon = new WeaponStats(100, SEVERING, Optional.of(new WeaponStats.Charge(Element.ICE, 1000)), 0);
        var zones = new HitZones(Map.of(SEVERING, 100f, CRUSHING, 100f), Map.of(Element.ICE, 100f));
        assertEquals(new Damage(physical, elemental, Critical.NONE), Damage.of(weapon, level, new Blow(SEVERING, 1, 1), zones, Critical.NONE));
        assertEquals(new Damage(10, 0, Critical.NONE), Damage.of(weapon, level, new Blow(CRUSHING, 0.1f, 0), zones, Critical.NONE), "shoulder");
    }
}
