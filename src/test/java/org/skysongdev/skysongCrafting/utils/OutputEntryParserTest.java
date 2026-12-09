package org.skysongdev.skysongCrafting.utils;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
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

    private static final RecipeTagIndex GROUPS = RecipeTagIndex.parse(Map.of("bulk_goods", List.of("nails")), null, w -> fail(w));

    @Test
    void outputTagsAreParallelToOutputItemsAndExpanded() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail*3", "missing", "flax"),
                Set.of("nail", "flax"), "out.yml", warnings::add);
        List<TemplateItem> tagged = OutputEntryParser.withOutputTags(
                List.of(List.of("nails"), List.of("ignored"), List.of("undesirable", "Bad")), 3, entries, GROUPS, "out.yml", warnings::add);

        assertEquals(Set.of("nails", "bulk_goods"), tagged.get(0).outputTags());
        assertEquals(0, tagged.get(0).entryIndex());
        assertEquals(Set.of("undesirable"), tagged.get(1).outputTags(), "flax keeps the tags written for entry 3");
        assertEquals(2, warnings.size(), warnings.toString()); // the missing item and the bad tag
        assertTrue(warnings.get(1).contains("output_tags entry 3") && warnings.get(1).contains("'Bad'"), warnings.get(1));
    }

    @Test
    void emptyListsAndAbsentKeyMeanNoTags() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail", "flax"), Set.of("nail", "flax"), "out.yml", warnings::add);

        assertSame(entries, OutputEntryParser.withOutputTags(null, 2, entries, GROUPS, "out.yml", warnings::add));
        List<TemplateItem> tagged = OutputEntryParser.withOutputTags(List.of(List.of(), List.of()), 2, entries, GROUPS, "out.yml", warnings::add);
        assertTrue(tagged.stream().allMatch(e -> e.outputTags().isEmpty()));
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void wrongOutputTagsLengthOrShapeRefusesTheOutput() {
        List<TemplateItem> entries = OutputEntryParser.entries(List.of("nail", "flax"), Set.of("nail", "flax"), "out.yml", warnings::add);

        assertNull(OutputEntryParser.withOutputTags(List.of(List.of("nails")), 2, entries, GROUPS, "out.yml", warnings::add));
        assertTrue(warnings.get(0).contains("'output_tags' has 1 entries but 'output_items' has 2"), warnings.get(0));
        assertNull(OutputEntryParser.withOutputTags("nails", 2, entries, GROUPS, "out.yml", warnings::add));
        assertEquals(2, warnings.size());
    }
}
