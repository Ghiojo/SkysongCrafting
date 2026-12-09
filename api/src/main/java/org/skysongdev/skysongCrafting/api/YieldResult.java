package org.skysongdev.skysongCrafting.api;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * One result of a craft as {@link CraftYieldEvent} shows it, before any modifier.
 *
 * @since 1.2.0
 */
public final class YieldResult {
    private final ItemStack item;
    private final int baseAmount;
    private final Set<String> outputTags;
    private final int entryIndex;

    /**
     * Only SkysongCrafting makes these. The item is copied.
     *
     * @param item       the item made, any amount (the copy holds one)
     * @param baseAmount how many the recipe gives without modifiers
     * @param outputTags the entry's output tags, expanded
     * @param entryIndex the entry's position in {@code output_items}, or {@code -1} for a composite result
     */
    public YieldResult(@NotNull ItemStack item, int baseAmount, @NotNull Set<String> outputTags, int entryIndex) {
        this.item = Objects.requireNonNull(item, "item").clone();
        this.item.setAmount(1);
        this.baseAmount = baseAmount;
        this.outputTags = Collections.unmodifiableSortedSet(new TreeSet<>(Objects.requireNonNull(outputTags, "outputTags")));
        this.entryIndex = entryIndex;
    }

    /** @return a copy of the item, with a stack amount of one; use {@link #baseAmount()} for the amount */
    public @NotNull ItemStack item() {
        return item.clone();
    }

    /** @return how many the recipe gives of this result without modifiers */
    public int baseAmount() {
        return baseAmount;
    }

    /**
     * @return the output entry's tags with every group above them; sorted and unmodifiable; empty for
     *         composite results and entries without tags
     */
    public @NotNull Set<String> outputTags() {
        return outputTags;
    }

    /**
     * @return the entry's position in the output file's {@code output_items}, counted from 0, or {@code -1}
     *         for a result of a composite output (which has no entries). Random outputs can give several
     *         results from the same entry.
     */
    public int entryIndex() {
        return entryIndex;
    }
}
