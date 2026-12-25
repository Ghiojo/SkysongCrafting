package org.skysongdev.skysongCrafting.data.tiers;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Ordered lists of items, each tied to a skill level: an item needs the level of the lowest tier that
 * lists it. One file in {@code tiers/}, shared by every recipe that names it.
 * <pre>
 *   # tiers/cooking_ingredients.yml
 *   skill: cooking
 *   unlisted: allow            # allow (default): an item no tier lists needs nothing; deny: refused
 *   tiers:
 *     novice:    ["#novice_ingredients"]
 *     expert:    ["#expert_ingredients", "saffron"]
 * </pre>
 * Instead of lists, {@code source: tag:ingredient_tier} reads each item's level id from a SkysongItems
 * string tag; an item without the tag counts as unlisted.
 *
 * @param tiers     level id (lowercase) to the crafting ids it lists (lowercase), lowest level first
 * @param sourceTag the string tag holding each item's level id; {@code null} when the tier lists decide
 */
public record TierLadder(String id, String skillId, Map<String, Set<String>> tiers, boolean denyUnlisted, String sourceTag) {
    public TierLadder {
        tiers = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(tiers));
    }

    /** What a ladder says about one item. */
    public sealed interface Verdict {
        /** The item needs this level (a skills.yml level id). */
        record Needs(String levelId) implements Verdict {}
        /** No tier lists the item and the ladder allows unlisted items. */
        record Free() implements Verdict {}
        /** No tier lists the item and the ladder denies unlisted items. */
        record Unknown() implements Verdict {}
    }

    /** The level the item needs by the tier lists: the lowest tier that lists it. */
    public Optional<String> listedTier(String craftingId) {
        if (craftingId == null) return Optional.empty();
        String id = craftingId.toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Set<String>> tier : tiers.entrySet()) {
            if (tier.getValue().contains(id)) return Optional.of(tier.getKey());
        }
        return Optional.empty();
    }

    /**
     * @param craftingId the item's crafting id, for tier lists
     * @param tagValue   the item's {@link #sourceTag()} value, for tag-sourced ladders; {@code null} when absent
     */
    public Verdict verdict(String craftingId, String tagValue) {
        Optional<String> level = sourceTag != null
                ? Optional.ofNullable(tagValue).map(String::trim).filter(v -> !v.isEmpty()).map(v -> v.toLowerCase(Locale.ROOT))
                : listedTier(craftingId);
        if (level.isPresent()) return new Verdict.Needs(level.get());
        return denyUnlisted ? new Verdict.Unknown() : new Verdict.Free();
    }

    /** The levels in order, lowest first, as listed. */
    public List<String> levels() {
        return List.copyOf(tiers.keySet());
    }
}
