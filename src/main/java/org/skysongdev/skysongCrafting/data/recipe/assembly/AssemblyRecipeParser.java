package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.bukkit.configuration.ConfigurationSection;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.utils.RecipeConditionParser;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the {@code inputs:} roles of an {@code ASSEMBLY} recipe. Any malformed role refuses the whole
 * recipe ({@code null}, after a warning naming the file and the role), so a recipe never accepts more
 * than its file says.
 */
public final class AssemblyRecipeParser {
    private AssemblyRecipeParser() {}

    private static final Pattern RANGE = Pattern.compile("\\s*(\\d+)\\s*(?:-\\s*(\\d+)\\s*)?");

    /**
     * @param inputs the recipe's {@code inputs} section; {@code null} when the key is missing
     * @param tags   ingredient tags by id ({@code tags/} files), for {@code #tag} entries
     * @return the roles in file order, or {@code null} after a warning
     */
    public static List<InputRole> parseRoles(ConfigurationSection inputs, Map<String, ? extends List<String>> tags,
                                             String fileName, Consumer<String> warnings) {
        String prefix = "Recipe " + fileName + ": ";
        if (inputs == null || inputs.getKeys(false).isEmpty()) {
            warnings.accept(prefix + "an ASSEMBLY recipe needs an 'inputs' map of roles. Recipe not loaded.");
            return null;
        }
        List<InputRole> roles = new ArrayList<>();
        for (String name : inputs.getKeys(false)) {
            ConfigurationSection section = inputs.getConfigurationSection(name);
            if (section == null) {
                warnings.accept(prefix + "input role '" + name + "' must be a map with 'accepts'. Recipe not loaded.");
                return null;
            }
            try {
                roles.add(parseRole(name, section, tags, warnings, prefix));
            } catch (IllegalArgumentException e) {
                warnings.accept(prefix + "input role '" + name + "': " + e.getMessage() + ". Recipe not loaded.");
                return null;
            }
        }
        warnOverlaps(roles, prefix, warnings);
        return roles;
    }

    private static InputRole parseRole(String name, ConfigurationSection section, Map<String, ? extends List<String>> tags,
                                       Consumer<String> warnings, String prefix) {
        List<String> tokens = section.getStringList("accepts");
        if (tokens.isEmpty()) throw new IllegalArgumentException("'accepts' must list at least one crafting id or #tag");
        Map<String, ConsumptionRule> accepted = new LinkedHashMap<>();
        for (String token : tokens) {
            ConsumptionRule rule = ConsumptionRule.parse(token);
            String bare = ConsumptionRule.strip(token);
            if (bare.contains("*")) {
                throw new IllegalArgumentException("'" + token + "' has a count; a role counts slots with 'count' instead");
            }
            if (bare.isEmpty()) throw new IllegalArgumentException("'accepts' has an empty entry");
            List<String> ids;
            if (bare.startsWith("#")) {
                List<String> tagged = tags.get(bare.substring(1));
                if (tagged == null || tagged.isEmpty()) {
                    throw new IllegalArgumentException("ingredient tag '" + bare + "' doesn't exist or is empty");
                }
                ids = tagged;
            } else {
                ids = List.of(bare);
            }
            for (String id : ids) {
                String key = id.trim().toLowerCase(Locale.ROOT);
                if (key.isEmpty()) continue;
                ConsumptionRule existing = accepted.get(key);
                if (existing != null && !existing.equals(rule)) {
                    throw new IllegalArgumentException("'" + key + "' is accepted twice with different consumption rules ("
                            + existing + " and " + rule + ")");
                }
                accepted.put(key, rule);
            }
        }
        int[] range = parseCount(section.get("count"));
        boolean distinct = section.getBoolean("distinct", false);
        List<RecipeCondition> where = RecipeConditionParser.parseWhere(section.getMapList("where"),
                prefix + "input role '" + name + "'", warnings);
        if (where == null) throw new IllegalArgumentException("its 'where' checks are malformed (see above)");
        return new InputRole(name, accepted, range[0], range[1], distinct, where);
    }

    /**
     * {@code count: 1}, {@code count: "1-5"}; missing means 1 to {@value InputRole#MAX_COUNT}.
     * @throws IllegalArgumentException for anything else
     */
    static int[] parseCount(Object raw) {
        if (raw == null) return new int[]{1, InputRole.MAX_COUNT};
        if (raw instanceof Number number) return new int[]{number.intValue(), number.intValue()};
        Matcher m = RANGE.matcher(String.valueOf(raw));
        if (!m.matches()) throw new IllegalArgumentException("'count' must be a number or a range like 1-5, got '" + raw + "'");
        int min = Integer.parseInt(m.group(1));
        int max = m.group(2) == null ? min : Integer.parseInt(m.group(2));
        return new int[]{min, max};
    }

    /** File order decides which role takes an item two roles accept; say so, since it's easy to miss. */
    private static void warnOverlaps(List<InputRole> roles, String prefix, Consumer<String> warnings) {
        for (int a = 0; a < roles.size(); a++) {
            for (int b = a + 1; b < roles.size(); b++) {
                for (String id : roles.get(b).acceptedIds()) {
                    if (roles.get(a).acceptedIds().contains(id)) {
                        warnings.accept(prefix + "input roles '" + roles.get(a).name() + "' and '" + roles.get(b).name()
                                + "' both accept '" + id + "'; '" + roles.get(a).name() + "' comes first in the file, so it takes it.");
                        break;
                    }
                }
            }
        }
    }
}
