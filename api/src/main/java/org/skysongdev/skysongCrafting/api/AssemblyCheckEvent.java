package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fired when an assembly recipe's budgets are checked: when the craft button is drawn ({@link #isPreview()})
 * and again when it is clicked, before anything is made or consumed. Listeners can read each budget, change
 * a capacity with {@link #addCapacity}, or refuse the craft by cancelling with a message.
 * <p>
 * SkysongCrafting gives the changes no meaning: a better stove from an economy plugin, a festival from a
 * calendar plugin, anything. It adds every change to the capacity of its budget and shows the labels on the button.
 * Fired for every assembly recipe that has budgets, on the main thread.
 *
 * @since 1.3.0
 */
public final class AssemblyCheckEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkstationInfo workstation;
    private final RecipeInfo recipe;
    private final boolean preview;
    private final List<AssemblyBudget> budgets;
    private final List<CapacityModifier> modifiers = new ArrayList<>();
    private boolean cancelled;
    private Component cancelMessage;

    public AssemblyCheckEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull RecipeInfo recipe,
                              boolean preview, @NotNull List<AssemblyBudget> budgets) {
        this.player = Objects.requireNonNull(player, "player");
        this.workstation = workstation;
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.preview = preview;
        this.budgets = List.copyOf(Objects.requireNonNull(budgets, "budgets"));
    }

    public @NotNull Player getPlayer() {
        return player;
    }

    /** The placed workstation; empty when the craft happens somewhere SkysongCrafting has no record of. */
    public @NotNull Optional<WorkstationInfo> getWorkstation() {
        return Optional.ofNullable(workstation);
    }

    public @NotNull RecipeInfo getRecipe() {
        return recipe;
    }

    /** True when the craft button is being drawn; false when the player clicked it. */
    public boolean isPreview() {
        return preview;
    }

    /** The recipe's budgets for this grid and player, before any change from this event. */
    public @NotNull List<AssemblyBudget> getBudgets() {
        return budgets;
    }

    /** The budget with this id, if the recipe has it. */
    public @NotNull Optional<AssemblyBudget> getBudget(@NotNull String budgetId) {
        return budgets.stream().filter(b -> b.id().equals(budgetId)).findFirst();
    }

    /**
     * Adds an amount to a budget's capacity (negative takes it off). A budget the recipe doesn't have is ignored.
     *
     * @return the change, as recorded
     */
    public @NotNull CapacityModifier addCapacity(@NotNull YieldSource source, @NotNull String budgetId, double amount) {
        CapacityModifier modifier = new CapacityModifier(source, budgetId, amount);
        modifiers.add(modifier);
        return modifier;
    }

    /** Every change asked for so far, in the order listeners asked. */
    public @NotNull List<CapacityModifier> getModifiers() {
        return Collections.unmodifiableList(modifiers);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    /** Refuses the craft; the button turns yellow and shows {@link #getCancelMessage()}. */
    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    public void setCancelMessage(@Nullable Component message) {
        this.cancelMessage = message;
    }

    public @NotNull Optional<Component> getCancelMessage() {
        return Optional.ofNullable(cancelMessage);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
