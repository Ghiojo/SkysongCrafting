package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class BudgetTest {
    private static final List<String> LEVELS = List.of("unskilled", "novice", "competent", "journeyman", "expert");
    private final List<String> warnings = new ArrayList<>();

    private static final BudgetParser.SkillLookup SKILLS = new BudgetParser.SkillLookup(
            written -> Set.of("cooking", "cook").contains(written.toLowerCase()) ? Optional.of("cooking") : Optional.empty(),
            written -> LEVELS.stream().filter(l -> l.equalsIgnoreCase(written)).findFirst());

    private List<Budget> parse(String yaml) {
        YamlConfiguration config = YamlConfiguration.loadConfiguration(new StringReader(yaml));
        return BudgetParser.parse(config.getConfigurationSection("budgets"), Set.of("vessel", "ingredients"), SKILLS,
                tag -> tag.equals("meal_space"), "stew.yml", warnings::add);
    }

    @Test
    void capacityByLevelUsesTheNearestLowerListedLevel() {
        Capacity capacity = Capacity.byLevel("cooking", Map.of("novice", 2.0, "Expert", 5.0));
        assertEquals(2, capacity.resolve(LEVELS, "novice"));
        assertEquals(2, capacity.resolve(LEVELS, "competent"));
        assertEquals(2, capacity.resolve(LEVELS, "journeyman"));
        assertEquals(5, capacity.resolve(LEVELS, "EXPERT"));
        assertEquals(2, capacity.resolve(LEVELS, "unskilled"), "below every listed level: the lowest listed");
        assertEquals(2, capacity.resolve(LEVELS, null), "no character: the lowest listed");
        assertEquals(2, capacity.resolve(List.of("apprentice"), "apprentice"), "levels gone from skills.yml: the smallest value");
    }

    @Test
    void fixedCapacityIgnoresLevels() {
        assertEquals(4, Capacity.fixed(4).resolve(LEVELS, "expert"));
        assertTrue(Capacity.fixed(4).isFixed());
        assertThrows(IllegalArgumentException.class, () -> Capacity.fixed(-1));
        assertThrows(IllegalArgumentException.class, () -> Capacity.byLevel("cooking", Map.of()));
    }

    @Test
    void failureLines() {
        assertNull(Budget.failure("Meal space", 3, 3, 0));
        assertEquals("Meal space 6 / 5", Budget.failure("Meal space", 6, 5, 0));
        assertEquals("Meal space 1 (at least 2)", Budget.failure("Meal space", 1, 5, 2));
        assertEquals("Meal space 2.5 / 2", Budget.failure("Meal space", 2.5, 2, 0));
        assertEquals(4, Budget.adjusted(3, List.of(1.0)));
        assertEquals(0, Budget.adjusted(1, List.of(-3.0)));
    }

    @Test
    void parsesBudgets() {
        List<Budget> budgets = parse("""
                budgets:
                  meal_space:
                    name: "Meal space"
                    roles: [ingredients]
                    cost: "tag:meal_space"
                    default_cost: 1
                    capacity:
                      skill: cook
                      by_level: { unskilled: 1, novice: 2, competent: 3, journeyman: 4, expert: 5 }
                  spoons:
                    capacity: 2
                    minimum: 1
                """);
        assertNotNull(budgets, warnings::toString);
        assertEquals(2, budgets.size());
        Budget meal = budgets.get(0);
        assertEquals("Meal space", meal.name());
        assertEquals("tag:meal_space", meal.costData());
        assertTrue(meal.counts("ingredients"));
        assertFalse(meal.counts("vessel"));
        assertEquals("cooking", meal.capacity().skillId());
        assertEquals(3, meal.capacity().resolve(LEVELS, "competent"));
        Budget spoons = budgets.get(1);
        assertEquals("spoons", spoons.name());
        assertTrue(spoons.counts("vessel"), "no roles: every role");
        assertNull(spoons.costData());
        assertEquals(1, spoons.defaultCost());
        assertEquals(1, spoons.minimum());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void noBudgetsIsFine() {
        assertEquals(List.of(), parse("name: x"));
    }

    @Test
    void malformedBudgetsRefuseTheRecipe() {
        assertNull(parse("budgets:\n  m:\n    cost: tag:meal_space\n"), "no capacity");
        assertNull(parse("budgets:\n  m:\n    capacity: lots\n"), "bad capacity");
        assertNull(parse("budgets:\n  m:\n    capacity: 2\n    roles: [garnish]\n"), "unknown role");
        assertNull(parse("budgets:\n  m:\n    capacity: 2\n    cost: tag:spice\n"), "unknown tag");
        assertNull(parse("budgets:\n  m:\n    capacity: 2\n    cost: marked:0;tag:meal_space\n"), "full placeholder");
        assertNull(parse("budgets:\n  m:\n    capacity: { skill: swimming, by_level: { novice: 1 } }\n"), "unknown skill");
        assertNull(parse("budgets:\n  m:\n    capacity: { skill: cooking, by_level: { master: 1 } }\n"), "unknown level");
        assertNull(parse("budgets:\n  m:\n    capacity: { skill: cooking }\n"), "no by_level");
        assertNull(parse("budgets:\n  m:\n    capacity: 2\n    default_cost: -1\n"), "negative default");
        assertNull(parse("budgets:\n  m: 5\n"), "not a map");
        assertEquals(10, warnings.size());
    }
}
