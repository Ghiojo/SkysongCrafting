package org.skysongdev.skysongCrafting.data.output.utils;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.output.OutputException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Covers how {@code cmd:TYPE:I} placeholders read an entry the item may not have. */
class PlaceholderParserTest {

    @Test
    void existingEntryIsRead() throws OutputException {
        assertEquals(2.5f, PlaceholderParser.indexed(List.of(1f, 2.5f), 1, 0f, "pivot;cmd:float:1"));
    }

    @Test
    void missingEntryReadsAsTheFiller() throws OutputException {
        assertEquals(0f, PlaceholderParser.indexed(List.of(1f), 4, 0f, "pivot;cmd:float:4"));
        assertEquals(0f, PlaceholderParser.indexed(List.<Float>of(), 0, 0f, "pivot;cmd:float:0"));
    }

    @Test
    void negativeIndexIsAnError() {
        assertThrows(OutputException.class, () -> PlaceholderParser.indexed(List.of("a"), -1, "", "pivot;cmd:string:-1"));
    }

    // --- tag:TAG_ID:I and tag:TAG_ID:size on array tags ---

    private static final List<String> EFFECTS = List.of("regen", "haste", "luck");

    @Test
    void arrayEntryIsReadByIndex() throws OutputException {
        assertEquals("regen", PlaceholderParser.arrayElement(EFFECTS, "0", "effects", "pivot;tag:effects:0"));
        assertEquals("luck", PlaceholderParser.arrayElement(EFFECTS, "2", "effects", "pivot;tag:effects:2"));
    }

    @Test
    void arraySizeIsCounted() throws OutputException {
        assertEquals("3", PlaceholderParser.arrayElement(EFFECTS, "size", "effects", "pivot;tag:effects:size"));
        assertEquals("0", PlaceholderParser.arrayElement(List.of(), "SIZE", "effects", "pivot;tag:effects:size"));
    }

    @Test
    void arrayIndexPastTheEndOrNegativeOrNotANumberIsAnError() {
        assertThrows(OutputException.class, () -> PlaceholderParser.arrayElement(EFFECTS, "3", "effects", "pivot;tag:effects:3"));
        assertThrows(OutputException.class, () -> PlaceholderParser.arrayElement(EFFECTS, "-1", "effects", "pivot;tag:effects:-1"));
        assertThrows(OutputException.class, () -> PlaceholderParser.arrayElement(EFFECTS, "first", "effects", "pivot;tag:effects:first"));
    }

    @Test
    void resolvedValuesAreCopied() {
        List<String> values = new java.util.ArrayList<>(List.of("a"));
        PlaceholderParser.Resolved resolved = new PlaceholderParser.Resolved(values, true);
        values.add("b");
        assertEquals(List.of("a"), resolved.values());
    }

    @Test
    void conversionsOfResolvedValues() throws OutputException {
        assertEquals(2.5f, PlaceholderParser.toFloat("2.5", "pivot;tag:w:0", "float value"));
        assertTrue(PlaceholderParser.toBoolean(" TRUE ", "true", "boolean value"));
        assertEquals(255, PlaceholderParser.toColor("255", "255", "color value").getBlue());
        assertThrows(OutputException.class, () -> PlaceholderParser.toBoolean("yes", "yes", "boolean value"));
    }
}
