package org.skysongdev.skysongCrafting.data.tags;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.RecipeInfo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** One entry per recipe file, tags = own + by_recipe + groups, and the known-tag list. */
class RecipeCatalogTest {
    @Test
    void recipeTagsCombineOwnByRecipeAndGroups() {
        RecipeTagIndex index = RecipeTagIndex.parse(Map.of("bulk_goods", List.of("nails", "linen")),
                Map.of("shapeless/linen_*", List.of("linen")), w -> fail(w));
        RecipeCatalog.Builder builder = new RecipeCatalog.Builder(index);

        assertEquals(Set.of("nails", "bulk_goods"), builder.recipeTags("shaped/nails", Set.of("nails")));
        assertEquals(Set.of("linen", "bulk_goods"), builder.recipeTags("shapeless/linen_shirt", Set.of()));
        assertEquals(Set.of(), builder.recipeTags("shaped/sword", Set.of()));
    }

    @Test
    void duplicateIdsKeepTheFirstAndWarn() {
        List<String> warnings = new ArrayList<>();
        RecipeCatalog.Builder builder = new RecipeCatalog.Builder(RecipeTagIndex.EMPTY);
        builder.add(new RecipeInfo("shaped/b", "B", "ANY", Set.of("x"), Set.of("x"), List.of()), warnings::add);
        builder.add(new RecipeInfo("shaped/a", "First", "ANY"), warnings::add);
        builder.add(new RecipeInfo("shaped/a", "Second", "ANY"), warnings::add);
        builder.noteTags(Set.of("undesirable"));
        RecipeCatalog catalog = builder.build();

        assertEquals(1, warnings.size());
        assertEquals("First", catalog.recipes().get("shaped/a").name());
        assertEquals(List.of("shaped/a", "shaped/b"), catalog.sorted().stream().map(RecipeInfo::id).toList());
        assertEquals(Set.of("x", "undesirable"), catalog.knownTags());
    }
}
