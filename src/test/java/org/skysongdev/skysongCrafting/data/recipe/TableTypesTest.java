package org.skysongdev.skysongCrafting.data.recipe;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** table_type as one key, a list of keys, or ANY; matched ignoring case. Plain strings only, no Bukkit objects. */
class TableTypesTest {
    private final List<String> warnings = new ArrayList<>();

    private List<String> parse(Object value) {
        return TableTypes.parse(value, "Recipe test.yml", warnings::add);
    }

    @Test
    void singleKeyStillWorks() {
        assertEquals(List.of("farmer"), parse("farmer"));
        assertEquals(List.of("farmer"), parse("  farmer "));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void listOfKeys() {
        assertEquals(List.of("farmer", "forester"), parse(List.of("farmer", "forester")));
        assertEquals(List.of("farmer", "forester"), parse(List.of("farmer", "Farmer", "forester")), "duplicates dropped");
        assertTrue(warnings.isEmpty());
    }

    @Test
    void anyWins() {
        assertEquals(List.of("ANY"), parse("any"));
        assertEquals(List.of("ANY"), parse(List.of("farmer", "ANY")));
    }

    @Test
    void missingOrEmptyMatchesNothing() {
        assertEquals(List.of("NONE"), parse(null));
        assertEquals(List.of("NONE"), parse(List.of()));
        assertEquals(List.of("NONE"), parse(""));
        assertFalse(TableTypes.allows(parse(null), "farmer"));
        assertFalse(warnings.isEmpty());
    }

    @Test
    void blankEntriesAreWarnedAndSkipped() {
        assertEquals(List.of("farmer"), parse(Arrays.asList("farmer", " ", null)));
        assertEquals(2, warnings.size());
    }

    @Test
    void allowsIgnoresCase() {
        List<String> tables = List.of("Farmer", "forester");
        assertTrue(TableTypes.allows(tables, "farmer"));
        assertTrue(TableTypes.allows(tables, "FORESTER"));
        assertFalse(TableTypes.allows(tables, "smith"));
        assertFalse(TableTypes.allows(tables, null));
        assertTrue(TableTypes.allows(List.of("ANY"), "smith"));
    }

    @Test
    void unknownListsKeysThatDidNotLoad() {
        assertEquals(List.of("Forester"), TableTypes.unknown(List.of("FARMER", "Forester"), Set.of("farmer", "smith")));
        assertTrue(TableTypes.unknown(List.of("ANY"), Set.of()).isEmpty());
        assertTrue(TableTypes.unknown(List.of("NONE"), Set.of()).isEmpty());
    }

    @Test
    void firstIsWhatTheApiReportsAsTableType() {
        assertEquals("farmer", TableTypes.first(List.of("farmer", "forester")));
    }
}
