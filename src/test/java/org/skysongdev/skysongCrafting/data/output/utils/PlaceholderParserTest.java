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
}
