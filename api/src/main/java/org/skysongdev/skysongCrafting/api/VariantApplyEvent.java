package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Fired when a player clicks a variant option on a variant station, after SkysongCrafting checked the skill,
 * the current look and the cost, and before anything changes. Listeners may refuse it with a message, or add
 * costs, which the player must also be able to pay.
 *
 * @since 1.3.0
 */
public final class VariantApplyEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkstationInfo workstation;
    private final ItemStack item;
    private final String setId;
    private final String categoryId;
    private final String optionId;
    private final List<VariantCost> costs;
    private final List<VariantCost> addedCosts = new ArrayList<>();
    private final Integer color;
    private final String colorSource;
    private boolean cancelled;
    private Component cancelMessage;

    public VariantApplyEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull ItemStack item,
                             @NotNull String setId, @NotNull String categoryId, @NotNull String optionId,
                             @NotNull List<VariantCost> costs) {
        this(player, workstation, item, setId, categoryId, optionId, costs, null, null);
    }

    /**
     * @param color       the RGB colour the player picked for a colour option; {@code null} for other options
     * @param colorSource how it was picked: {@code hex} or {@code dye}; {@code null} for other options
     */
    public VariantApplyEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull ItemStack item,
                             @NotNull String setId, @NotNull String categoryId, @NotNull String optionId,
                             @NotNull List<VariantCost> costs, @Nullable Integer color, @Nullable String colorSource) {
        this.color = color;
        this.colorSource = colorSource;
        this.player = Objects.requireNonNull(player, "player");
        this.workstation = workstation;
        this.item = Objects.requireNonNull(item, "item").clone();
        this.setId = Objects.requireNonNull(setId, "setId");
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
        this.optionId = Objects.requireNonNull(optionId, "optionId");
        this.costs = List.copyOf(Objects.requireNonNull(costs, "costs"));
    }

    public @NotNull Player getPlayer() {
        return player;
    }

    public @NotNull Optional<WorkstationInfo> getWorkstation() {
        return Optional.ofNullable(workstation);
    }

    /** A copy of the item before the change. */
    public @NotNull ItemStack getItem() {
        return item.clone();
    }

    /** The variant set (file in variants/) the option comes from. */
    public @NotNull String getSetId() {
        return setId;
    }

    public @NotNull String getCategoryId() {
        return categoryId;
    }

    public @NotNull String getOptionId() {
        return optionId;
    }

    /** The option's own costs, as its file lists them. */
    public @NotNull List<VariantCost> getCosts() {
        return costs;
    }

    /** The RGB colour picked for a colour option; empty for other options. */
    public @NotNull java.util.OptionalInt getColor() {
        return color == null ? java.util.OptionalInt.empty() : java.util.OptionalInt.of(color);
    }

    /** How the colour was picked: {@code hex} (typed in the dialog) or {@code dye}; empty for other options. */
    public @NotNull Optional<String> getColorSource() {
        return Optional.ofNullable(colorSource);
    }

    /** Adds a cost the player must also pay, taken from their inventory with the option's own. */
    public void addCost(@NotNull VariantCost cost) {
        addedCosts.add(Objects.requireNonNull(cost, "cost"));
    }

    public @NotNull List<VariantCost> getAddedCosts() {
        return Collections.unmodifiableList(addedCosts);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    /** Refuses the change and tells the player why. */
    public void cancel(@NotNull Component message) {
        this.cancelled = true;
        this.cancelMessage = Objects.requireNonNull(message, "message");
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
