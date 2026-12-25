package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class AssemblyRecipeParserTest {

    private final List<String> warnings = new ArrayList<>();
    private static final Map<String, List<String>> TAGS = Map.of(
            "cooking_ingredients", List.of("carrot", "Onion", "trout"));

    private List<InputRole> parse(String yaml) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return AssemblyRecipeParser.parseRoles(config.getConfigurationSection("inputs"), TAGS, "stew.yml", warnings::add);
    }

    @Test
    void rolesLoadInFileOrderWithTagsExpanded() {
        List<InputRole> roles = parse("""
                inputs:
                  vessel:
                    accepts: ["wooden_bowl!keep"]
                    count: 1
                  ingredients:
                    accepts: ["#cooking_ingredients", "saffron"]
                    count: 1-5
                    distinct: true
                    where:
                      - check: "tag:freshness"
                        operator: ">"
                        value: 0
                """);
        assertNotNull(roles, warnings::toString);
        assertEquals(List.of("vessel", "ingredients"), roles.stream().map(InputRole::name).toList());
        InputRole vessel = roles.get(0);
        assertEquals(1, vessel.min());
        assertEquals(1, vessel.max());
        assertEquals(ConsumptionRule.KEEP_ITEM, vessel.ruleFor("WOODEN_BOWL"));
        InputRole ingredients = roles.get(1);
        assertTrue(ingredients.accepts("onion"));
        assertTrue(ingredients.accepts("saffron"));
        assertFalse(ingredients.accepts("wooden_bowl"));
        assertEquals(5, ingredients.max());
        assertTrue(ingredients.distinct());
        assertEquals(1, ingredients.where().size());
        RecipeCondition check = ingredients.where().get(0);
        assertEquals("marked:0", check.getItem());
        assertEquals("tag:freshness", check.getCheck());
        assertTrue(warnings.isEmpty(), warnings::toString);
    }

    @Test
    void missingCountMeansOneOrMore() {
        List<InputRole> roles = parse("""
                inputs:
                  anything:
                    accepts: ["carrot"]
                """);
        assertNotNull(roles);
        assertEquals(1, roles.get(0).min());
        assertEquals(InputRole.MAX_COUNT, roles.get(0).max());
    }

    @Test
    void missingInputsRefusesTheRecipe() {
        assertNull(parse("name: stew"));
        assertTrue(warnings.get(0).contains("'inputs'"));
    }

    @Test
    void unknownTagRefusesTheRecipe() {
        assertNull(parse("""
                inputs:
                  ingredients:
                    accepts: ["#spices"]
                """));
        assertTrue(warnings.get(0).contains("#spices"));
    }

    @Test
    void malformedRolesRefuseTheRecipe() {
        assertNull(parse("inputs:\n  ingredients:\n    count: 2\n"), "no accepts");
        assertNull(parse("inputs:\n  ingredients:\n    accepts: [\"carrot*2\"]\n"), "count in accepts");
        assertNull(parse("inputs:\n  ingredients:\n    accepts: [\"carrot\"]\n    count: lots\n"), "bad count");
        assertNull(parse("inputs:\n  ingredients:\n    accepts: [\"carrot\"]\n    count: 5-1\n"), "reversed range");
        assertNull(parse("inputs:\n  ingredients:\n    accepts: [\"carrot\", \"carrot!keep\"]\n"), "two rules");
        assertNull(parse("inputs:\n  ingredients:\n    accepts: [\"carrot\"]\n    where:\n      - check: material\n"), "bad where");
        assertNull(parse("inputs:\n  ingredients: carrot\n"), "not a map");
    }

    @Test
    void overlappingRolesAreWarnedAbout() {
        List<InputRole> roles = parse("""
                inputs:
                  garnish:
                    accepts: ["carrot"]
                    count: 0-1
                  ingredients:
                    accepts: ["#cooking_ingredients"]
                """);
        assertNotNull(roles);
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("both accept 'carrot'"));
    }

    @Test
    void countParsing() {
        assertArrayEquals(new int[]{3, 3}, AssemblyRecipeParser.parseCount(3));
        assertArrayEquals(new int[]{3, 3}, AssemblyRecipeParser.parseCount("3"));
        assertArrayEquals(new int[]{1, 5}, AssemblyRecipeParser.parseCount(" 1 - 5 "));
        assertThrows(IllegalArgumentException.class, () -> AssemblyRecipeParser.parseCount("1-"));
    }
}
