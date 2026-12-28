package org.skysongdev.skysongCrafting.data.recipe;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ShapedPatternTest {

    private final List<String> warnings = new ArrayList<>();

    private List<ShapedPattern.Placement> place(List<?> rows, List<Boolean> marks) {
        return ShapedPattern.placements(rows, marks, "Recipe test.yml", warnings::add);
    }

    private static List<String> empty() {
        return new ArrayList<>(Collections.nCopies(25, ""));
    }

    private static final String N = "copper_nugget";

    private static List<List<String>> nail() {
        return List.of(List.of(N, N), List.of("", N), List.of("", N));
    }

    @Test
    void fullGridStaysWhereItIsWritten() {
        List<List<String>> rows = new ArrayList<>();
        for (int r = 0; r < 5; r++) rows.add(List.of("", "", r == 2 ? "iron" : "", "", ""));
        List<ShapedPattern.Placement> placements = place(rows, List.of());
        assertEquals(1, placements.size());
        List<String> expected = empty();
        expected.set(12, "iron");
        assertEquals(expected, placements.get(0).cells());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void nailFitsEveryPositionAndKeepsItsBlankCells() {
        List<ShapedPattern.Placement> placements = place(nail(), List.of());
        // 2 wide and 3 tall: 4 columns x 3 rows of positions.
        assertEquals(12, placements.size());
        List<String> topLeft = empty();
        topLeft.set(0, N); topLeft.set(1, N); topLeft.set(6, N); topLeft.set(11, N);
        assertEquals(topLeft, placements.get(0).cells());
        List<String> bottomRight = empty();
        bottomRight.set(13, N); bottomRight.set(14, N); bottomRight.set(19, N); bottomRight.set(24, N);
        assertEquals(bottomRight, placements.get(11).cells());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void blankEdgesOfASmallerPatternStillCount() {
        // 3 cells wide with a blank first column: it can only move across 3 columns, not 4.
        List<ShapedPattern.Placement> placements = place(List.of(List.of("", N, N)), List.of());
        assertEquals(3 * 5, placements.size());
        assertEquals("", placements.get(0).cells().get(0));
        assertEquals(N, placements.get(0).cells().get(1));
    }

    @Test
    void marksMoveWithThePattern() {
        List<Boolean> marks = List.of(true, false, false, false, false, true);
        List<ShapedPattern.Placement> placements = place(nail(), marks);
        ShapedPattern.Placement last = placements.get(placements.size() - 1);
        List<Boolean> expected = new ArrayList<>(Collections.nCopies(25, false));
        expected.set(13, true);
        expected.set(24, true);
        assertEquals(expected, last.marks());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void marksOfTheWrongSizeAreWarnedAbout() {
        place(nail(), List.of(true));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("marking_pattern"));
    }

    @Test
    void unevenRowsAreNotLoaded() {
        assertNull(place(List.of(List.of(N, N), List.of(N)), List.of()));
        assertTrue(warnings.get(0).contains("different lengths"));
    }

    @Test
    void tooLargeIsNotLoaded() {
        assertNull(place(List.of(List.of(N, N, N, N, N, N)), List.of()));
        assertTrue(warnings.get(0).contains("larger than"));
    }

    @Test
    void noIngredientsIsNotLoaded() {
        assertNull(place(List.of(List.of("", "")), List.of()));
        assertTrue(warnings.get(0).contains("no ingredients"));
    }

    @Test
    void rowThatIsNotAListIsNotLoaded() {
        assertNull(place(List.of("copper_nugget"), List.of()));
        assertEquals(1, warnings.size());
    }

    @Test
    void nullCellsAreBlank() {
        List<Object> row = new ArrayList<>();
        row.add(null);
        row.add(N);
        List<ShapedPattern.Placement> placements = place(List.of(row), List.of());
        assertEquals("", placements.get(0).cells().get(0));
        assertEquals(N, placements.get(0).cells().get(1));
    }
}
