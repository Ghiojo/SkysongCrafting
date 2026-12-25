package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.ApiStatus;
import org.jetbrains.annotations.NotNull;

import java.util.List;

/**
 * The looks variant stations offer, so another plugin (such as a shop) can list them without the menu.
 * Must be called on the server's main thread.
 *
 * @since 1.3.0
 */
@ApiStatus.NonExtendable
public interface Variants {
    /** The ids of every loaded variant set (files in {@code variants/}), sorted. */
    @NotNull List<String> sets();

    /**
     * Every option of every loaded set that applies to the item, in set, category and file order, with its
     * state for this player. Options of sets that hide locked ones are listed too.
     */
    @NotNull List<VariantOptionInfo> optionsFor(@NotNull ItemStack item, @NotNull Player player);
}
