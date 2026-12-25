package org.skysongdev.skysongCrafting.api;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * A change to one budget's capacity asked for by a listener of {@link AssemblyCheckEvent}: the amount is
 * added to the capacity (a negative amount takes it off; the capacity never goes below 0).
 *
 * @param source   who asked for it; its label is shown on the craft button
 * @param budgetId the budget it changes, such as {@code meal_space}
 * @param amount   what to add to the capacity
 * @since 1.3.0
 */
public record CapacityModifier(@NotNull YieldSource source, @NotNull String budgetId, double amount) {
    public CapacityModifier {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(budgetId, "budgetId");
        if (!Double.isFinite(amount)) throw new IllegalArgumentException("amount must be a finite number");
    }
}
