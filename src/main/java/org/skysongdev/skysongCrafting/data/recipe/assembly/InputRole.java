package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One named group of inputs of an assembly recipe: which crafting ids it accepts (with how each is
 * consumed), how many occupied slots it takes, and the checks each of its inputs must pass.
 * <pre>
 *   inputs:
 *     ingredients:
 *       accepts: ["#cooking_ingredients", "wooden_spoon!keep"]
 *       count: 1-5
 *       distinct: true
 *       where:
 *         - check: "tag:freshness"
 *           operator: ">"
 *           value: 0
 * </pre>
 * A role counts occupied slots, not items: a stack of five in one slot is one input and gives up one item.
 */
public final class InputRole {
    /** The most slots any grid has (the 5x5 workbench). */
    public static final int MAX_COUNT = 25;

    private final String name;
    private final Map<String, ConsumptionRule> accepted;
    private final int min;
    private final int max;
    private final boolean distinct;
    private final List<RecipeCondition> where;

    /**
     * @param accepted crafting id (any case) to how an input with that id is consumed
     * @throws IllegalArgumentException when the count range or the accepted ids don't make sense
     */
    public InputRole(String name, Map<String, ConsumptionRule> accepted, int min, int max, boolean distinct, List<RecipeCondition> where) {
        if (min < 0 || max < min || max > MAX_COUNT) {
            throw new IllegalArgumentException("count must be between 0 and " + MAX_COUNT + " with the smaller number first, got " + min + "-" + max);
        }
        if (accepted.isEmpty()) throw new IllegalArgumentException("accepts no items");
        Map<String, ConsumptionRule> lower = new LinkedHashMap<>();
        accepted.forEach((id, rule) -> lower.put(id.toLowerCase(Locale.ROOT), rule));
        this.name = name;
        this.accepted = Map.copyOf(lower);
        this.min = min;
        this.max = max;
        this.distinct = distinct;
        this.where = List.copyOf(where);
    }

    public String name() { return name; }
    public int min() { return min; }
    public int max() { return max; }
    public boolean distinct() { return distinct; }
    public List<RecipeCondition> where() { return where; }

    /** The crafting ids this role accepts, lowercase. */
    public Set<String> acceptedIds() { return accepted.keySet(); }

    public boolean accepts(String craftingId) {
        return craftingId != null && accepted.containsKey(craftingId.toLowerCase(Locale.ROOT));
    }

    /** How an input with this id is consumed; consume one for an id the role doesn't accept. */
    public ConsumptionRule ruleFor(String craftingId) {
        if (craftingId == null) return ConsumptionRule.CONSUME_ONE;
        return accepted.getOrDefault(craftingId.toLowerCase(Locale.ROOT), ConsumptionRule.CONSUME_ONE);
    }
}
