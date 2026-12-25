package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.bukkit.configuration.ConfigurationSection;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Reads the optional {@code budgets:} of an assembly recipe. Any malformed budget refuses the whole recipe
 * ({@code null}, after a warning naming the file and budget), so a recipe never loses a limit it was given.
 */
public final class BudgetParser {
    private BudgetParser() {}

    /** Looks skills and levels up in SkysongStats' skills.yml; plain functions so the parser stays testable. */
    public record SkillLookup(Function<String, Optional<String>> skillId, Function<String, Optional<String>> levelId) {
    }

    /**
     * @param budgets   the {@code budgets} section; {@code null} when the recipe has none
     * @param roleNames the recipe's role names, so {@code roles} can be checked
     * @param tagExists whether a SkysongItems tag exists, so {@code cost: tag:X} can be checked
     * @return the budgets in file order (empty when there are none), or {@code null} after a warning
     */
    public static List<Budget> parse(ConfigurationSection budgets, Set<String> roleNames, SkillLookup skills,
                                     Predicate<String> tagExists, String fileName, Consumer<String> warnings) {
        List<Budget> parsed = new ArrayList<>();
        if (budgets == null) return parsed;
        String prefix = "Recipe " + fileName + ": ";
        for (String id : budgets.getKeys(false)) {
            ConfigurationSection section = budgets.getConfigurationSection(id);
            try {
                if (section == null) throw new IllegalArgumentException("must be a map with 'capacity'");
                parsed.add(parseBudget(id, section, roleNames, skills, tagExists));
            } catch (IllegalArgumentException e) {
                warnings.accept(prefix + "budget '" + id + "': " + e.getMessage() + ". Recipe not loaded.");
                return null;
            }
        }
        return parsed;
    }

    private static Budget parseBudget(String id, ConfigurationSection section, Set<String> roleNames, SkillLookup skills,
                                      Predicate<String> tagExists) {
        String name = section.getString("name", id);
        Set<String> roles = new LinkedHashSet<>(section.getStringList("roles"));
        for (String role : roles) {
            if (!roleNames.contains(role)) throw new IllegalArgumentException("'roles' names '" + role + "', which isn't one of the recipe's input roles " + roleNames);
        }
        String cost = section.getString("cost");
        if (cost != null) {
            cost = cost.trim();
            if (cost.isEmpty() || cost.contains(";")) throw new IllegalArgumentException("'cost' must be placeholder data such as tag:meal_space, got '" + cost + "'");
            if (cost.toLowerCase().startsWith("tag:")) {
                String tag = cost.substring(4).split(":", 2)[0];
                if (!tagExists.test(tag)) throw new IllegalArgumentException("'cost' reads tag '" + tag + "', which isn't registered in SkysongItems");
            }
        }
        double defaultCost = number(section.get("default_cost"), 1, "default_cost");
        if (defaultCost < 0) throw new IllegalArgumentException("'default_cost' can't be negative");
        double minimum = number(section.get("minimum"), 0, "minimum");
        Capacity capacity = parseCapacity(section.get("capacity"), section.getConfigurationSection("capacity"), skills);
        return new Budget(id, name, roles, cost, defaultCost, capacity, minimum);
    }

    private static Capacity parseCapacity(Object raw, ConfigurationSection section, SkillLookup skills) {
        if (raw == null) throw new IllegalArgumentException("missing 'capacity' (a number, or skill + by_level)");
        if (section == null) return Capacity.fixed(number(raw, 0, "capacity"));
        String written = section.getString("skill", "");
        if (written.isBlank()) throw new IllegalArgumentException("'capacity' needs a 'skill' for its 'by_level' values");
        String skillId = skills.skillId().apply(written.trim()).orElseThrow(() -> new IllegalArgumentException(
                "invalid skill '" + written + "': SkysongStats' skills.yml has no skill with that id or alias"));
        ConfigurationSection levels = section.getConfigurationSection("by_level");
        if (levels == null || levels.getKeys(false).isEmpty()) throw new IllegalArgumentException("'capacity' needs 'by_level' values");
        Map<String, Double> byLevel = new LinkedHashMap<>();
        for (String level : levels.getKeys(false)) {
            String levelId = skills.levelId().apply(level).orElseThrow(() -> new IllegalArgumentException(
                    "invalid skill level '" + level + "': SkysongStats' skills.yml has no level with that id or name"));
            byLevel.put(levelId, number(levels.get(level), 0, "by_level." + level));
        }
        return Capacity.byLevel(skillId, byLevel);
    }

    private static double number(Object raw, double fallback, String key) {
        if (raw == null) return fallback;
        if (raw instanceof Number n) return n.doubleValue();
        try {
            return Double.parseDouble(String.valueOf(raw).trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("'" + key + "' must be a number, got '" + raw + "'");
        }
    }
}
