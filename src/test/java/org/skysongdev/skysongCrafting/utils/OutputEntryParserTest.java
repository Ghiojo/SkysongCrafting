package org.skysongdev.skysongCrafting.utils;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** output_items entries keep their file index, and chances follow them. */
class OutputEntryParserTest {
    private final List<String> warnings = new ArrayList<>();

    @Test
    void entriesKeepTheirFileIndexWhenOneIsSkipped() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail*3", "missing", "flax"),
                Set.of("nail", "flax"), "out.yml", warnings::add);

        assertEquals(List.of(new TemplateItem("nail", 3, 0), new TemplateItem("flax", 1, 2)), entries);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("'missing'"), warnings.get(0));
    }

    @Test
    void chancesFollowTheEntriesTheyWereWrittenFor() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail", "missing", "flax"),
                Set.of("nail", "flax"), "out.yml", warnings::add);

        // Before the fix the 0.3 of the missing item went to flax.
        assertEquals(List.of(0.5f, 0.2f), OutputEntryParser.alignedChances(List.of(0.5f, 0.3f, 0.2f), 3, entries, "out.yml", warnings::add));
    }

    @Test
    void wrongChancesLengthRefusesTheOutput() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail", "flax"), Set.of("nail", "flax"), "out.yml", warnings::add);

        assertNull(OutputEntryParser.alignedChances(List.of(1.0f), 2, entries, "out.yml", warnings::add));
        assertTrue(warnings.get(0).contains("'chances' has 1 entries but 'output_items' has 2"), warnings.get(0));
    }
}
