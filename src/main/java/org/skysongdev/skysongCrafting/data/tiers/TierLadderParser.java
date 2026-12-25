package org.skysongdev.skysongCrafting.data.tiers;

import org.bukkit.configuration.ConfigurationSection;
import org.skysongdev.skysongCrafting.data.recipe.assembly.BudgetParser;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * Reads one {@code tiers/} file into a {@link TierLadder}. A malformed file is skipped ({@code null}, after a
 * warning naming it), and recipes that use it are then refused, so no ingredient is ever left ungated by mistake.
 */
public final class TierLadderParser {
    private TierLadderParser() {}

    /**
     * @param levelOrder every skills.yml level id, lowest first, to sort the tiers
     * @param tags       ingredient tags by id, already resolved, for {@code #tag} entries
     * @param tagExists  whether a SkysongItems tag exists, for {@code source: tag:X}
     */
    public static TierLadder parse(String id, ConfigurationSection yaml, BudgetParser.SkillLookup skills, List<String> levelOrder,
                                   Map<String, ? extends List<String>> tags, Predicate<String> tagExists, Consumer<String> warnings) {
        String prefix = "Tier ladder tiers/" + id + ": ";
        try {
            String written = yaml.getString("skill", "");
            if (written.isBlank()) throw new IllegalArgumentException("missing 'skill'");
            String skillId = skills.skillId().apply(written.trim()).orElseThrow(() -> new IllegalArgumentException(
                    "invalid skill '" + written + "': SkysongStats' skills.yml has no skill with that id or alias"));
            String unlisted = yaml.getString("unlisted", "allow").trim().toLowerCase(Locale.ROOT);
            if (!unlisted.equals("allow") && !unlisted.equals("deny")) {
                throw new IllegalArgumentException("'unlisted' must be allow or deny, got '" + unlisted + "'");
            }
            String source = yaml.getString("source");
            String sourceTag = null;
            if (source != null && !source.isBlank()) {
                if (!source.trim().toLowerCase(Locale.ROOT).startsWith("tag:")) {
                    throw new IllegalArgumentException("'source' must be tag:TAG_ID, got '" + source + "'");
                }
                sourceTag = source.trim().substring(4).trim();
                if (!tagExists.test(sourceTag)) throw new IllegalArgumentException("'source' reads tag '" + sourceTag + "', which isn't registered in SkysongItems");
            }
            Map<String, Set<String>> tiers = parseTiers(yaml.getConfigurationSection("tiers"), skills, levelOrder, tags, prefix, warnings);
            if (sourceTag == null && tiers.isEmpty()) throw new IllegalArgumentException("needs 'tiers' (or 'source: tag:TAG_ID')");
            return new TierLadder(id, skillId, tiers, unlisted.equals("deny"), sourceTag);
        } catch (IllegalArgumentException e) {
            warnings.accept(prefix + e.getMessage() + ". Ladder not loaded; recipes using it are refused.");
            return null;
        }
    }

    private static Map<String, Set<String>> parseTiers(ConfigurationSection section, BudgetParser.SkillLookup skills, List<String> levelOrder,
                                                       Map<String, ? extends List<String>> tags, String prefix, Consumer<String> warnings) {
        Map<String, Set<String>> byLevel = new HashMap<>();
        if (section == null) return new LinkedHashMap<>();
        Map<String, String> firstTier = new HashMap<>();
        for (String level : section.getKeys(false)) {
            String levelId = skills.levelId().apply(level).orElseThrow(() -> new IllegalArgumentException(
                    "invalid skill level '" + level + "': SkysongStats' skills.yml has no level with that id or name")).toLowerCase(Locale.ROOT);
            Set<String> ids = byLevel.computeIfAbsent(levelId, k -> new LinkedHashSet<>());
            for (String entry : section.getStringList(level)) {
                String trimmed = entry.trim();
                List<String> items;
                if (trimmed.startsWith("#")) {
                    List<String> tagged = tags.get(trimmed.substring(1));
                    if (tagged == null) throw new IllegalArgumentException("tier '" + level + "' lists ingredient tag '" + trimmed + "', which doesn't exist");
                    items = tagged;
                } else {
                    items = List.of(trimmed);
                }
                for (String item : items) {
                    String key = item.trim().toLowerCase(Locale.ROOT);
                    if (key.isEmpty()) continue;
                    String earlier = firstTier.putIfAbsent(key, levelId);
                    if (earlier != null && !earlier.equals(levelId)) {
                        warnings.accept(prefix + "'" + key + "' is in tiers '" + earlier + "' and '" + levelId + "'; the lower one counts.");
                    }
                    ids.add(key);
                }
            }
        }
        List<String> order = new ArrayList<>(byLevel.keySet());
        List<String> lowerOrder = levelOrder.stream().map(l -> l.toLowerCase(Locale.ROOT)).toList();
        order.sort(Comparator.comparingInt(lowerOrder::indexOf));
        Map<String, Set<String>> sorted = new LinkedHashMap<>();
        for (String level : order) sorted.put(level, byLevel.get(level));
        return sorted;
    }
}
