package dev.wyverncraft.client.rules;

import dev.wyverncraft.client.rules.SetGrid.Line;
import dev.wyverncraft.client.rules.SetGrid.Piece;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class SetGridTest {
    private static Line<String> line(String set, String... cells) {
        return new Line<>(set, Arrays.asList(cells));
    }

    @Test
    void eachSetHasItsLineAndEachPlaceItsColumn() {
        assertEquals(List.of(line("a", "helmet a", null, "belt a", null, null), line("b", null, null, "belt b", null, "boots b")),
                SetGrid.of(List.of(new Piece<>("a", 2, "belt a"), new Piece<>("b", 4, "boots b"), new Piece<>("a", 0, "helmet a"), new Piece<>("b", 2, "belt b"))));
    }

    /** Two helmets for one set: nothing is hidden, and the lines of a set stay together. */
    @Test
    void aSecondPieceForAPlaceGoesUnderTheFirst() {
        assertEquals(List.of(line("a", "one", "chest", null, null, null), line("a", "two", null, null, null, null), line("b", "three", null, null, null, null)),
                SetGrid.of(List.of(new Piece<>("a", 0, "one"), new Piece<>("b", 0, "three"), new Piece<>("a", 0, "two"), new Piece<>("a", 1, "chest"))));
    }

    @Test
    void whatHasNoPlaceFillsTheLine() {
        assertEquals(List.of(line("", "1", "2", "3", "4", "5"), line("", "6", null, null, null, null)),
                SetGrid.of(List.of("1", "2", "3", "4", "5", "6").stream().map(each -> new Piece<>("", -1, each)).toList()));
        assertEquals(List.of(), SetGrid.of(List.<Piece<String>>of()));
    }
}
