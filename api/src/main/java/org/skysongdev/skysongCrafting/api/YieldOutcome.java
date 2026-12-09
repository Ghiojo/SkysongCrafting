package org.skysongdev.skysongCrafting.api;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * What happened to one result of a finished craft: how many the recipe gives, how many the player got and
 * which {@link YieldModifier}s changed it. Read it from {@link CraftFinishedEvent#getYield()}.
 *
 * @since 1.2.0
 */
public final class YieldOutcome {
    private final ItemStack item;
    private final int baseAmount;
    private final int finalAmount;
    private final Set<String> outputTags;
    private final int entryIndex;
    private final List<YieldModifier> applied;

    /**
     * Only SkysongCrafting makes these. The item is copied.
     *
     * @param item        the item made (the copy holds one)
     * @param baseAmount  how many the recipe gives without modifiers
     * @param finalAmount how many the player got
     * @param outputTags  the entry's output tags, expanded
     * @param entryIndex  the entry's position in {@code output_items}, or {@code -1} for a composite result
     * @param applied     the modifiers that changed this result, in the order they were added
     */
    public YieldOutcome(@NotNull ItemStack item, int baseAmount, int finalAmount, @NotNull Set<String> outputTags, int entryIndex,
                        @NotNull List<YieldModifier> applied) {
        this.item = Objects.requireNonNull(item, "item").clone();
        this.item.setAmount(1);
        this.baseAmount = baseAmount;
        this.finalAmount = finalAmount;
        this.outputTags = Collections.unmodifiableSortedSet(new TreeSet<>(Objects.requireNonNull(outputTags, "outputTags")));
        this.entryIndex = entryIndex;
        this.applied = List.copyOf(Objects.requireNonNull(applied, "applied"));
    }

    /** @return a copy of the item, with a stack amount of one */
    public @NotNull ItemStack item() {
        return item.clone();
    }

    /** @return how many the recipe gives of this result without modifiers */
    public int baseAmount() {
        return baseAmount;
    }

    /** @return how many the player got, after modifiers, rounding and the safety limits */
    public int finalAmount() {
        return finalAmount;
    }

    /** @return the output entry's tags with every group above them; sorted and unmodifiable */
    public @NotNull Set<String> outputTags() {
        return outputTags;
    }

    /** @return the entry's position in {@code output_items}, or {@code -1} for a composite result */
    public int entryIndex() {
        return entryIndex;
    }

    /**
     * @return the modifiers that matched this result and were used; empty when none matched or the recipe's
     *         yield is locked; unmodifiable
     */
    public @NotNull List<YieldModifier> applied() {
        return applied;
    }
}
