package org.skysongdev.skysongCrafting.api;

import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;

/**
 * A variant option as other plugins see it, for one item and player.
 *
 * @param setId      the variant set (file in {@code variants/})
 * @param categoryId the category within the set
 * @param optionId   the option within the category
 * @param name       the option's name, MiniMessage
 * @param current    whether this is the item's current look
 * @param skillsMet  whether the player meets the option's skill requirements
 * @param affordable whether the player's inventory pays the option's costs
 * @param colored    whether the player picks a colour for it
 * @param costs      the option's costs, as its file lists them
 * @since 1.3.0
 */
public record VariantOptionInfo(@NotNull String setId, @NotNull String categoryId, @NotNull String optionId, @NotNull String name,
                                boolean current, boolean skillsMet, boolean affordable, boolean colored,
                                @NotNull List<VariantCost> costs) {
    public VariantOptionInfo {
        Objects.requireNonNull(setId, "setId");
        Objects.requireNonNull(categoryId, "categoryId");
        Objects.requireNonNull(optionId, "optionId");
        Objects.requireNonNull(name, "name");
        costs = List.copyOf(Objects.requireNonNull(costs, "costs"));
    }

    /** Whether the player could apply it now: not the current look, skills met, costs paid. */
    public boolean usable() {
        return !current && skillsMet && affordable;
    }
}
