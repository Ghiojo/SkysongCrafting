package org.skysongdev.skysongCrafting.api;

import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

/**
 * The tier ladders in {@code tiers/}: which skill level each ingredient needs, so another plugin can reuse them.
 *
 * @since 1.3.0
 */
@ApiStatus.NonExtendable
public interface TierLadders {
    /** The ids of every loaded ladder (file names without extension), sorted. */
    @NotNull List<String> ids();

    /** The SkysongStats skill id a ladder is about; empty when there is no such ladder. */
    @NotNull Optional<String> skillOf(@NotNull String ladderId);

    /**
     * The skills.yml level id the item needs by the ladder: the lowest tier listing its crafting id, or, for a
     * ladder with {@code source: tag:X}, the item's tag value. Empty when the ladder doesn't list the item or
     * doesn't exist.
     */
    @NotNull Optional<String> tierOf(@NotNull String ladderId, @NotNull ItemStack item);
}
