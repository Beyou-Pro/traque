package dev.wyverncraft.client.rules;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Puts the pieces of a set side by side, each one under those of the other sets that are worn at the same place. */
public final class SetGrid {
    public static final int COLUMNS = 5;

    /** @param column -1 for the first one that is free */
    public record Piece<T>(String set, int column, T value) {}

    /** @param cells one for each column, null where there is nothing */
    public record Line<T>(String set, List<T> cells) {}

    private SetGrid() {}

    /** In the order where the sets first come. A set with two pieces for one place gets another line. */
    public static <T> List<Line<T>> of(List<Piece<T>> pieces) {
        Map<String, List<Line<T>>> sets = new LinkedHashMap<>();
        for (Piece<T> piece : pieces) {
            var lines = sets.computeIfAbsent(piece.set(), any -> new ArrayList<>());
            if (lines.stream().noneMatch(line -> put(line, piece))) {
                Line<T> line = new Line<>(piece.set(), Arrays.asList(newCells()));
                put(line, piece);
                lines.add(line);
            }
        }
        return sets.values().stream().flatMap(List::stream).toList();
    }

    @SuppressWarnings("unchecked")
    private static <T> T[] newCells() {
        return (T[]) new Object[COLUMNS];
    }

    private static <T> boolean put(Line<T> line, Piece<T> piece) {
        int column = piece.column() < 0 ? line.cells().indexOf(null) : piece.column();
        if (column < 0 || line.cells().get(column) != null) {
            return false;
        }
        line.cells().set(column, piece.value());
        return true;
    }
}
