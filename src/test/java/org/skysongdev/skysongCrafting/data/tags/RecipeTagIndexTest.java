package org.skysongdev.skysongCrafting.data.tags;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.RecipeTags;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** recipe_tags.yml: tag syntax, groups of groups, loop cutting and by_recipe patterns. */
class RecipeTagIndexTest {
    private final List<String> warnings = new ArrayList<>();

    private static Map<String, Object> map(Object... keysAndValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) map.put((String) keysAndValues[i], keysAndValues[i + 1]);
        return map;
    }

    @Test
    void tagSyntax() {
        assertTrue(RecipeTags.isValid("nails"));
        assertTrue(RecipeTags.isValid("bulk_goods"));
        assertTrue(RecipeTags.isValid("economy:bulk"));
        assertTrue(RecipeTags.isValid("a-b.c_9"));
        assertFalse(RecipeTags.isValid("Nails"));
        assertFalse(RecipeTags.isValid("two words"));
        assertFalse(RecipeTags.isValid(""));
        assertFalse(RecipeTags.isValid(":bulk"));
        assertFalse(RecipeTags.isValid("economy:"));
        assertFalse(RecipeTags.isValid("a:b:c"));
        assertFalse(RecipeTags.isValid("#nails"));
        assertFalse(RecipeTags.isValid(null));
    }

    @Test
    void tagListSkipsInvalidEntriesWithAWarning() {
        Set<String> tags = RecipeTagIndex.parseTagList(List.of("nails", "Rope", "economy:bulk", "nails"), "Recipe a.yml, recipe_tags", warnings::add);
        assertEquals(List.of("nails", "economy:bulk"), List.copyOf(tags));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("Recipe a.yml") && warnings.get(0).contains("'Rope'"), warnings.get(0));

        assertTrue(RecipeTagIndex.parseTagList(null, "x", warnings::add).isEmpty());
        assertTrue(RecipeTagIndex.parseTagList("nails", "x", warnings::add).isEmpty());
        assertEquals(2, warnings.size(), "a plain string instead of a list is warned about");
    }

    @Test
    void groupsExpandUpwardsThroughGroupsOfGroups() {
        RecipeTagIndex index = RecipeTagIndex.parse(map(
                "bulk_goods", List.of("nails", "rope"),
                "trade_goods", List.of("bulk_goods", "linen")), null, warnings::add);

        assertEquals(Set.of("nails", "bulk_goods", "trade_goods"), index.expand(List.of("nails")));
        assertEquals(Set.of("linen", "trade_goods"), index.expand(List.of("linen")));
        assertEquals(Set.of("loose"), index.expand(List.of("loose")));
        assertEquals(Set.of("bulk_goods", "nails", "rope", "linen"), index.members("trade_goods"));
        assertEquals(Set.of("nails", "rope"), index.members("bulk_goods"));
        assertTrue(index.members("nails").isEmpty());
        assertEquals(Set.of("bulk_goods", "linen"), index.groups().get("trade_goods"));
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void groupLoopsAreCutWithAWarning() {
        RecipeTagIndex index = RecipeTagIndex.parse(map(
                "a", List.of("b", "x"),
                "b", List.of("c"),
                "c", List.of("a"),
                "self", List.of("self", "y")), null, warnings::add);

        assertEquals(1, warnings.size(), warnings.toString());
        assertTrue(warnings.get(0).contains("a -> b -> c -> a"), warnings.get(0));
        // The edge that closed the loop (c contains a) is gone; the rest stays.
        assertEquals(Set.of(), index.groups().get("c"));
        assertEquals(Set.of("x", "a"), index.expand(List.of("x")));
        assertEquals(Set.of("c", "b", "a"), index.expand(List.of("c")));
        assertEquals(Set.of("y"), index.members("self"));
    }

    @Test
    void invalidGroupNamesAndMembersAreSkipped() {
        RecipeTagIndex index = RecipeTagIndex.parse(map(
                "Bad Group", List.of("nails"),
                "good", List.of("nails", "NOPE")), null, warnings::add);
        assertEquals(Set.of("good"), index.groups().keySet());
        assertEquals(Set.of("nails"), index.groups().get("good"));
        assertEquals(2, warnings.size(), warnings.toString());
    }

    @Test
    void byRecipeStarMatchesWithinOnePathPart() {
        RecipeTagIndex index = RecipeTagIndex.parse(map("textiles", List.of("linen")), map(
                "shapeless/linen_*", List.of("linen"),
                "*/iron_*", List.of("iron"),
                "shaped/exact", List.of("exact")), warnings::add);

        assertEquals(Set.of("linen"), index.byRecipe("shapeless/linen_shirt"));
        assertEquals(Set.of("linen"), index.byRecipe("shapeless/linen_"));
        assertTrue(index.byRecipe("shapeless/linen/shirt").isEmpty());
        assertTrue(index.byRecipe("shapeless/wool_shirt").isEmpty());
        assertEquals(Set.of("iron"), index.byRecipe("shaped/iron_sword"));
        assertTrue(index.byRecipe("shaped/tools/iron_axe").isEmpty());
        assertEquals(Set.of("exact"), index.byRecipe("shaped/exact"));
        assertTrue(index.byRecipe("shaped/exact2").isEmpty());
        // Regex characters in ids are literal.
        assertTrue(RecipeTagIndex.globToRegex("a.b").matcher("a.b").matches());
        assertFalse(RecipeTagIndex.globToRegex("a.b").matcher("axb").matches());
    }

    @Test
    void mentionedTagsCoverGroupsMembersAndByRecipe() {
        RecipeTagIndex index = RecipeTagIndex.parse(map("bulk", List.of("nails")), map("x/*", List.of("economy:special")), warnings::add);
        assertEquals(Set.of("bulk", "nails", "economy:special"), index.mentionedTags());
        assertTrue(RecipeTagIndex.EMPTY.mentionedTags().isEmpty());
        assertEquals(Set.of("q"), RecipeTagIndex.EMPTY.expand(List.of("q")));
    }
}
