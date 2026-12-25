package org.skysongdev.skysongCrafting.integration.brewing;

import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;

import java.util.List;
import java.util.Set;

/** TheBrewingProject recipes as {@link RecipeInfo}s, tagged by {@code recipe_tags.yml}. */
final class BrewRecipes {
    private BrewRecipes() {
    }

    /**
     * The recipe {@code brewing/<recipeName>}, named after the recipe, with the tags {@code by_recipe} gives
     * that id and their groups, and no skill requirements.
     */
    static RecipeInfo info(String recipeName, RecipeTagIndex tags) {
        String id = RecipeInfo.BREW_ID_PREFIX + recipeName;
        Set<String> expanded = tags.expand(tags.byRecipe(id));
        return new RecipeInfo(id, recipeName, RecipeInfo.BREWING_CAULDRON, Set.of(), expanded, List.of(),
                RecipeInfo.BREW_TYPE);
    }
}
