package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

import java.util.Set;

/**
 * One line of an option's {@code cost.items}, in the recipe ingredient syntax: {@code spruce_planks*2},
 * {@code #dyes}, {@code chisel^1} (takes a charge), {@code hammer!keep} (must be carried, nothing taken).
 *
 * @param written    as the file wrote it, for messages
 * @param ingredient the id or #tag with its ^N / !keep suffix, without *N (as {@code VariantCost} gives it)
 * @param ids     the crafting ids that count (lowercase; a #tag expanded)
 * @param amount  how many items ({@code *N}, default 1)
 */
public record CostEntry(String written, String ingredient, Set<String> ids, int amount, ConsumptionRule rule) {
    public CostEntry {
        ids = Set.copyOf(ids);
    }
}
