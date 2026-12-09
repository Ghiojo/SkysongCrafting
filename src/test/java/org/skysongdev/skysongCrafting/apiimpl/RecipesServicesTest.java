package org.skysongdev.skysongCrafting.apiimpl;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.api.RecipeTags;
import org.skysongdev.skysongCrafting.api.Recipes;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** The Recipes and RecipeTags services over a hand-built catalog. */
class RecipesServicesTest {
    private static RecipeCatalog catalog() {
        RecipeTagIndex index = RecipeTagIndex.parse(Map.of("bulk_goods", List.of("nails", "rope")), null, w -> fail(w));
        RecipeCatalog.Builder builder = new RecipeCatalog.Builder(index);
        builder.add(info(builder, "shaped/nails", "nails"), w -> fail(w));
        builder.add(info(builder, "shapeless/rope", "rope", "economy:cheap"), w -> fail(w));
        builder.add(info(builder, "shaped/sword"), w -> fail(w));
        return builder.build();
    }

    private static RecipeInfo info(RecipeCatalog.Builder builder, String id, String... own) {
        Set<String> ownTags = Set.of(own);
        return new RecipeInfo(id, id, "ANY", ownTags, builder.recipeTags(id, ownTags), List.of());
    }

    private static List<String> ids(List<RecipeInfo> recipes) {
        return recipes.stream().map(RecipeInfo::id).toList();
    }

    @Test
    void recipesQueriesUseExpandedTags() {
        RecipeCatalog catalog = catalog();
        Recipes recipes = new RecipesImpl(() -> catalog);

        assertEquals(List.of("shaped/nails", "shaped/sword", "shapeless/rope"), ids(recipes.all()));
        assertEquals("shaped/sword", recipes.byId("shaped/sword").orElseThrow().id());
        assertTrue(recipes.byId("shaped/missing").isEmpty());
        assertEquals(List.of("shaped/nails", "shapeless/rope"), ids(recipes.withTag("bulk_goods")));
        assertEquals(List.of("shaped/nails"), ids(recipes.withTag("nails")));
        assertEquals(List.of("shaped/nails", "shapeless/rope"), ids(recipes.withAnyTag(List.of("nails", "economy:cheap"))));
        assertEquals(List.of("shapeless/rope"), ids(recipes.withAllTags(List.of("bulk_goods", "economy:cheap"))));
        assertTrue(recipes.withAnyTag(List.of()).isEmpty());
        assertEquals(3, recipes.withAllTags(List.of()).size());
        assertEquals(Set.of("nails"), recipes.byId("shaped/nails").orElseThrow().ownTags());
        assertEquals(Set.of("bulk_goods", "nails"), recipes.byId("shaped/nails").orElseThrow().tags());
    }

    @Test
    void recipeTagsService() {
        RecipeCatalog catalog = catalog();
        RecipeTags tags = new RecipeTagsImpl(() -> catalog);

        assertEquals(Set.of("bulk_goods", "nails", "rope", "economy:cheap"), tags.known());
        assertEquals(Map.of("bulk_goods", Set.of("nails", "rope")), tags.groups());
        assertEquals(Set.of("nails", "bulk_goods"), tags.expand("nails"));
        assertEquals(Set.of("nails", "rope"), tags.members("bulk_goods"));
        assertThrows(UnsupportedOperationException.class, () -> tags.known().add("x"));
    }
}
