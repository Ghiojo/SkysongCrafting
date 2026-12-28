package org.skysongdev.skysongCrafting.data.recipe;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

/**
 * Turns a shaped recipe's {@code pattern} rows into the 5x5 grids it matches.
 * <p>
 * Every pattern is a rectangle: all rows have the same number of cells. A full 5x5 pattern matches only
 * where it is written. A smaller pattern, such as a nail 2 wide and 3 tall, matches anywhere it fits in
 * the 5x5 grid. Its size is exactly the rows and cells it declares (blank ones included, never trimmed),
 * its blank cells must stay empty, and so must every slot outside it. The {@code marking_pattern} moves
 * with the pattern.
 * <p>
 * Pure: no Bukkit types, so it is tested without a server.
 */
public final class ShapedPattern {
    /** Rows and columns of the workbench grid. */
    public static final int SIZE = 5;

    /**
     * One position of the pattern in the grid.
     * @param cells the 25 ingredient tokens, left to right and top to bottom; "" for an empty slot
     * @param marks the 25 marks, parallel to {@code cells}
     */
    public record Placement(List<String> cells, List<Boolean> marks) { }

    private ShapedPattern() { }

    /**
     * @param rows  the {@code pattern} value: a list of rows, each a list of tokens ({@code null} cells are blank)
     * @param marks the {@code marking_pattern} flattened in reading order; empty when there is none
     * @param where what to name in warnings, such as {@code Recipe nail.yml}
     * @param warn  receives the warnings
     * @return every placement the recipe matches, or {@code null} (after a warning) when it can't load
     */
    public static List<Placement> placements(List<?> rows, List<Boolean> marks, String where, Consumer<String> warn) {
        if (rows == null || rows.isEmpty()) {
            warn.accept(where + " has an empty 'pattern'. Recipe not loaded.");
            return null;
        }
        List<List<String>> grid = new ArrayList<>();
        for (Object row : rows) {
            if (!(row instanceof List<?> cells)) {
                warn.accept(where + ": every 'pattern' row must be a list such as [\"a\", \"\", \"b\"], but one is '" + row
                        + "'. Recipe not loaded.");
                return null;
            }
            List<String> line = new ArrayList<>();
            for (Object cell : cells) line.add(cell == null ? "" : String.valueOf(cell).trim());
            grid.add(line);
        }
        int width = grid.get(0).size();
        for (List<String> line : grid) {
            if (line.size() != width) {
                warn.accept(where + ": 'pattern' rows have different lengths; every row needs the same number of cells,"
                        + " blank ones written as \"\". Recipe not loaded.");
                return null;
            }
        }
        int height = grid.size();
        if (height > SIZE || width > SIZE) {
            warn.accept(where + ": 'pattern' is " + width + " wide and " + height + " tall, larger than the " + SIZE + "x" + SIZE
                    + " workbench grid. Recipe not loaded.");
            return null;
        }

        boolean hasIngredient = grid.stream().flatMap(List::stream).anyMatch(cell -> !cell.isEmpty());
        if (!hasIngredient) {
            warn.accept(where + ": 'pattern' has no ingredients. Recipe not loaded.");
            return null;
        }

        List<Boolean> markGrid = markGrid(marks, width * height, where, warn);
        List<Placement> placements = new ArrayList<>();
        int maxRow = SIZE - height;
        int maxColumn = SIZE - width;
        for (int rowOffset = 0; rowOffset <= maxRow; rowOffset++) {
            for (int columnOffset = 0; columnOffset <= maxColumn; columnOffset++) {
                List<String> cells = new ArrayList<>(Collections.nCopies(SIZE * SIZE, ""));
                List<Boolean> placedMarks = new ArrayList<>(Collections.nCopies(SIZE * SIZE, false));
                for (int r = 0; r < height; r++) {
                    for (int c = 0; c < width; c++) {
                        int slot = (r + rowOffset) * SIZE + (c + columnOffset);
                        cells.set(slot, grid.get(r).get(c));
                        placedMarks.set(slot, markGrid.get(r * width + c));
                    }
                }
                placements.add(new Placement(List.copyOf(cells), List.copyOf(placedMarks)));
            }
        }
        return placements;
    }

    /** The marks laid out like the pattern; missing ones are false. Warns when the count doesn't fit the pattern. */
    private static List<Boolean> markGrid(List<Boolean> marks, int cellCount, String where, Consumer<String> warn) {
        List<Boolean> grid = new ArrayList<>(Collections.nCopies(cellCount, false));
        if (marks == null || marks.isEmpty()) return grid;
        if (marks.size() != cellCount) {
            warn.accept(where + ": 'marking_pattern' has " + marks.size() + " cells but 'pattern' has " + cellCount
                    + ". It should have the same rows and columns as 'pattern'; "
                    + (marks.size() < cellCount ? "the missing cells count as false." : "the extra cells are ignored."));
        }
        for (int i = 0; i < cellCount && i < marks.size(); i++) grid.set(i, Boolean.TRUE.equals(marks.get(i)));
        return grid;
    }
}
