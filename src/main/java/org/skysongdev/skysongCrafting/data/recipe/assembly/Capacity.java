package org.skysongdev.skysongCrafting.data.recipe.assembly;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The most a budget may hold: a fixed number, or a value per skill level of one skill.
 * <pre>
 *   capacity: 5
 *   capacity:
 *     skill: cooking
 *     by_level: { unskilled: 1, novice: 2, competent: 3, journeyman: 4, expert: 5 }
 * </pre>
 * A level missing from {@code by_level} takes the value of the nearest lower level listed; a player below
 * every listed level, or with no active character, gets the lowest listed level's value.
 */
public final class Capacity {
    private final Double fixed;
    private final String skillId;
    private final Map<String, Double> byLevel;

    private Capacity(Double fixed, String skillId, Map<String, Double> byLevel) {
        this.fixed = fixed;
        this.skillId = skillId;
        this.byLevel = byLevel;
    }

    public static Capacity fixed(double value) {
        if (value < 0) throw new IllegalArgumentException("capacity can't be negative");
        return new Capacity(value, null, Map.of());
    }

    /** @param byLevel level id (any case) to capacity, at least one entry */
    public static Capacity byLevel(String skillId, Map<String, Double> byLevel) {
        if (byLevel.isEmpty()) throw new IllegalArgumentException("'by_level' needs at least one level");
        Map<String, Double> lower = new LinkedHashMap<>();
        byLevel.forEach((level, value) -> {
            if (value < 0) throw new IllegalArgumentException("capacity for '" + level + "' can't be negative");
            lower.put(level.toLowerCase(Locale.ROOT), value);
        });
        return new Capacity(null, skillId, Map.copyOf(lower));
    }

    /** The skill whose level decides the capacity; {@code null} for a fixed capacity. */
    public String skillId() {
        return skillId;
    }

    public boolean isFixed() {
        return fixed != null;
    }

    /**
     * @param levelIds      every level id of skills.yml, lowest first
     * @param playerLevelId the player's level id in {@link #skillId()}; {@code null} without an active character
     */
    public double resolve(List<String> levelIds, String playerLevelId) {
        if (fixed != null) return fixed;
        List<String> lower = levelIds.stream().map(id -> id.toLowerCase(Locale.ROOT)).toList();
        int index = playerLevelId == null ? -1 : lower.indexOf(playerLevelId.toLowerCase(Locale.ROOT));
        for (int i = index; i >= 0; i--) {
            Double value = byLevel.get(lower.get(i));
            if (value != null) return value;
        }
        for (String level : lower) {
            Double value = byLevel.get(level);
            if (value != null) return value;
        }
        // Only levels skills.yml no longer has: the smallest listed value is the safe choice.
        return byLevel.values().stream().mapToDouble(Double::doubleValue).min().orElse(0);
    }
}
