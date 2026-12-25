package org.skysongdev.skysongCrafting.api;

import org.jetbrains.annotations.NotNull;

import java.util.Objects;

/**
 * One budget of an assembly recipe for one craft, such as meal space: what the inputs add up to and the
 * most it may hold, before any {@link AssemblyCheckEvent} change.
 *
 * @param id       the budget's key in the recipe file, such as {@code meal_space}
 * @param name     the name the craft button shows, such as {@code Meal space}
 * @param used     what the inputs add up to
 * @param capacity the most the budget may hold, from the recipe (a number, or a value for the player's skill level)
 * @param minimum  the least it must hold; 0 when the recipe sets none
 * @since 1.3.0
 */
public record AssemblyBudget(@NotNull String id, @NotNull String name, double used, double capacity, double minimum) {
    public AssemblyBudget {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
    }
}
