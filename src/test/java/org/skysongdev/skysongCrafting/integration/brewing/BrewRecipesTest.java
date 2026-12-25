package org.skysongdev.skysongCrafting.integration.brewing;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** TheBrewingProject recipes become brewing/<name> recipes that recipe_tags.yml can tag. */
class BrewRecipesTest {
    @Test
    void namesTheRecipeUnderBrewing() {
        RecipeInfo info = BrewRecipes.info("wheat_beer", RecipeTagIndex.EMPTY);

        assertEquals("brewing/wheat_beer", info.id());
        assertEquals("wheat_beer", info.name());
        assertEquals(RecipeInfo.BREWING_CAULDRON, info.tableType());
        assertEquals(RecipeInfo.BREW_TYPE, info.type());
        assertTrue(info.isBrew());
        assertFalse(info.isAssembly());
        assertTrue(info.tags().isEmpty());
        assertTrue(info.ownTags().isEmpty());
        assertTrue(info.skillRequirements().isEmpty());
    }

    @Test
    void takesTagsByRecipeIdWithTheirGroups() {
        List<String> warnings = new ArrayList<>();
        RecipeTagIndex index = RecipeTagIndex.parse(Map.of("drinks", List.of("brews")),
                Map.of("brewing/*", List.of("brews"), "brewing/wheat_*", List.of("economy:bulk"),
                        "shapeless/*", List.of("not_a_brew")),
                warnings::add);

        RecipeInfo info = BrewRecipes.info("wheat_beer", index);

        assertEquals(Set.of("brews", "drinks", "economy:bulk"), info.tags());
        assertTrue(info.ownTags().isEmpty());
        assertTrue(info.hasTag("drinks"));
        assertTrue(warnings.isEmpty(), warnings::toString);
    }

    @Test
    void otherRecipesAreNotBrews() {
        assertFalse(new RecipeInfo("shaped/iron_sword", "Iron Sword", "anvil").isBrew());
    }
}
