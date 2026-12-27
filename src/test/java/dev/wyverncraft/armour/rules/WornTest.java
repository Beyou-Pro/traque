package dev.wyverncraft.armour.rules;

import dev.wyverncraft.damage.rules.Element;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** With made-up skills and sets: no shipped item has any yet. */
class WornTest {
    private static final Map<String, Integer> HIGHEST = Map.of("attack", 7, "calm", 3);
    private static final Map<String, ArmourSet> SETS = Map.of("tester", new ArmourSet(List.of(
            new ArmourSet.Bonus(4, Map.of("calm", 1, "attack", 1)), new ArmourSet.Bonus(2, Map.of("calm", 1)))));

    private static Worn worn(List<ArmourPiece> pieces) {
        return Worn.of(pieces, skill -> HIGHEST.getOrDefault(skill, 0), SETS::get);
    }

    private static ArmourPiece piece(int defence, Map<Element, Integer> resistances, Map<String, Integer> skills, String set) {
        return new ArmourPiece(defence, resistances, skills, Optional.ofNullable(set));
    }

    @Test
    void nothingWorn() {
        assertEquals(Worn.NOTHING, worn(List.of()));
        assertEquals(0, Worn.NOTHING.level("attack"));
        assertEquals(0, Worn.NOTHING.resistance(Element.FIRE));
    }

    @Test
    void piecesAddUp() {
        var worn = worn(List.of(piece(7, Map.of(Element.FIRE, -5, Element.ICE, 3), Map.of("attack", 2), null),
                piece(10, Map.of(Element.FIRE, 2), Map.of("attack", 1, "calm", 1), null)));
        assertEquals(17, worn.defence());
        assertEquals(-3, worn.resistance(Element.FIRE));
        assertEquals(3, worn.resistance(Element.ICE));
        assertEquals(0, worn.resistance(Element.VOID));
        assertEquals(Map.of("attack", 3, "calm", 1), worn.skills());
    }

    @Test
    void levelsStopAtTheHighest() {
        assertEquals(7, worn(Collections.nCopies(5, piece(0, Map.of(), Map.of("attack", 2), null))).level("attack"));
    }

    @Test
    void aSkillThatDoesNotExistIsIgnored() {
        assertEquals(Map.of(), worn(List.of(piece(0, Map.of(), Map.of("unknown", 2), null))).skills());
    }

    @ParameterizedTest
    @CsvSource({"1, 0, 0", "2, 1, 0", "3, 1, 0", "4, 2, 1", "5, 2, 1"})
    void setBonusesComeWithEnoughPieces(int pieces, int calm, int attack) {
        var worn = worn(Collections.nCopies(pieces, piece(1, Map.of(), Map.of(), "tester")));
        assertEquals(pieces, worn.pieces("tester"));
        assertEquals(calm, worn.level("calm"));
        assertEquals(attack, worn.level("attack"));
    }

    @Test
    void piecesOfOtherSetsDoNotHelp() {
        var tester = piece(1, Map.of(), Map.of(), "tester");
        var other = piece(1, Map.of(), Map.of(), "other");
        assertEquals(0, worn(List.of(tester, other, other)).level("calm"));
        assertEquals(1, worn(List.of(tester, other, tester)).level("calm"));
    }

    @Test
    void theBonusOfASetCannotPassTheHighestEither() {
        assertEquals(3, worn(Collections.nCopies(4, piece(1, Map.of(), Map.of("calm", 1), "tester"))).level("calm"));
    }
}
