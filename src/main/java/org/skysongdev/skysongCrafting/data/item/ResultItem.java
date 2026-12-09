package org.skysongdev.skysongCrafting.data.item;

import org.bukkit.inventory.ItemStack;

import java.util.Set;

/**
 * One item a craft produces, already built, and how many of it to give.
 * The stack is new for every craft, so the workbench may change and place it.
 *
 * @param entryIndex the output entry it came from (its position in {@code output_items}), or {@code -1}
 *                   for a composite result
 * @param outputTags the entry's output tags, expanded; empty for composite results
 */
public record ResultItem(ItemStack item, int amount, int entryIndex, Set<String> outputTags) {
    public ResultItem {
        outputTags = Set.copyOf(outputTags);
    }

    /** A result that comes from no output entry (composite outputs). */
    public ResultItem(ItemStack item, int amount) {
        this(item, amount, -1, Set.of());
    }
}
