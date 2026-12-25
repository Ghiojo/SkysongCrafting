package org.skysongdev.skysongCrafting.api;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * One cost of applying a variant, as {@link VariantApplyEvent} lists it.
 *
 * @param ingredient in the recipe ingredient syntax: a crafting id or {@code #tag}, with an optional
 *                   {@code ^N} (take N charges) or {@code !keep} (must be carried, nothing taken)
 * @param amount     how many items, at least 1
 * @since 1.3.0
 */
public record VariantCost(@NotNull String ingredient, int amount) {
    public VariantCost {
        Objects.requireNonNull(ingredient, "ingredient");
        if (ingredient.isBlank()) throw new IllegalArgumentException("ingredient must not be blank");
        if (amount < 1) throw new IllegalArgumentException("amount must be at least 1, got " + amount);
    }
}
