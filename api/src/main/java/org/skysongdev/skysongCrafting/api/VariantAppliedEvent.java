package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Objects;
import java.util.Optional;

/**
 * Fired after a variant was applied: the cost was taken and the item in the station replaced.
 * The items are copies; changing them changes nothing.
 *
 * @since 1.3.0
 */
public final class VariantAppliedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkstationInfo workstation;
    private final ItemStack before;
    private final ItemStack after;
    private final String setId;
    private final String categoryId;
    private final String optionId;

    public VariantAppliedEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull ItemStack before,
                               @NotNull ItemStack after, @NotNull String setId, @NotNull String categoryId, @NotNull String optionId) {
        this.player = Objects.requireNonNull(player, "player");
        this.workstation = workstation;
        this.before = Objects.requireNonNull(before, "before").clone();
        this.after = Objects.requireNonNull(after, "after").clone();
        this.setId = Objects.requireNonNull(setId, "setId");
        this.categoryId = Objects.requireNonNull(categoryId, "categoryId");
        this.optionId = Objects.requireNonNull(optionId, "optionId");
    }

    public @NotNull Player getPlayer() {
        return player;
    }

    public @NotNull Optional<WorkstationInfo> getWorkstation() {
        return Optional.ofNullable(workstation);
    }

    public @NotNull ItemStack getBefore() {
        return before.clone();
    }

    public @NotNull ItemStack getAfter() {
        return after.clone();
    }

    public @NotNull String getSetId() {
        return setId;
    }

    public @NotNull String getCategoryId() {
        return categoryId;
    }

    public @NotNull String getOptionId() {
        return optionId;
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
