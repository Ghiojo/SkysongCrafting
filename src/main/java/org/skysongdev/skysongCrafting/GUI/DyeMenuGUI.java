package org.skysongdev.skysongCrafting.GUI;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.data.menus.MenuItems;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.utils.GUIUtils;

import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;

/**
 * The small menu where one player puts in a dye for a colour option. It is the player's own, not shared like
 * the station, so two players picking colours don't take each other's dye. The dye goes back to the player
 * when the menu closes, unless Accept used it up.
 */
public class DyeMenuGUI implements InventoryHolder {
    private final Inventory inventory;
    private final MenuLayout.DyeMenu layout;
    private final Function<ItemStack, ItemStack> preview;
    private final BiFunction<Inventory, Integer, Boolean> accept;
    private final Runnable back;
    private boolean finished;

    /**
     * @param preview the item in the colour of a dye, or {@code null} when that item isn't an accepted dye
     * @param accept  applies the option with the dye in (inventory, slot); true when it was applied
     * @param back    returns the player to the station
     */
    public DyeMenuGUI(MenuLayout.DyeMenu layout, Function<ItemStack, ItemStack> preview,
                      BiFunction<Inventory, Integer, Boolean> accept, Runnable back) {
        this.layout = layout;
        this.preview = preview;
        this.accept = accept;
        this.back = back;
        this.inventory = Bukkit.createInventory(this, layout.size(), MenuItems.text(SkysongCrafting.GetMM(), layout.title(), Map.of()));
        draw();
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    private void draw() {
        for (int slot = 0; slot < layout.size(); slot++) {
            if (slot == layout.dyeSlot()) continue;
            inventory.setItem(slot, layout.filler() == null ? null : MenuItems.build(layout.filler(), Map.of()));
        }
        for (Map.Entry<String, MenuLayout.Button> button : layout.buttons().entrySet()) {
            ItemStack item = MenuItems.build(button.getValue().item(), Map.of());
            ItemMeta meta = item.getItemMeta();
            meta.getPersistentDataContainer().set(GUIUtils.ClickableKey, PersistentDataType.STRING, "dye:" + button.getKey());
            item.setItemMeta(meta);
            inventory.setItem(button.getValue().slot(), item);
        }
        ItemStack dye = inventory.getItem(layout.dyeSlot());
        ItemStack shown = dye == null || dye.getType() == Material.AIR ? null : preview.apply(dye);
        inventory.setItem(layout.previewSlot(), shown);
    }

    public void onClick(InventoryClickEvent event) {
        Player player = (Player) event.getWhoClicked();
        int raw = event.getRawSlot();
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);
            return;
        }
        if (raw >= layout.size()) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
                ItemStack moving = event.getCurrentItem();
                ItemStack in = inventory.getItem(layout.dyeSlot());
                if (moving != null && moving.getType() != Material.AIR && (in == null || in.getType() == Material.AIR)) {
                    inventory.setItem(layout.dyeSlot(), moving.clone());
                    event.setCurrentItem(null);
                }
                later();
            }
            return;
        }
        if (raw == layout.dyeSlot()) {
            later();
            return;
        }
        event.setCancelled(true);
        ItemStack clicked = event.getCurrentItem();
        if (clicked == null || clicked.getItemMeta() == null) return;
        String action = clicked.getItemMeta().getPersistentDataContainer().get(GUIUtils.ClickableKey, PersistentDataType.STRING);
        if ("dye:back".equals(action)) {
            player.closeInventory();
        } else if ("dye:accept".equals(action)) {
            ItemStack dye = inventory.getItem(layout.dyeSlot());
            if (dye == null || dye.getType() == Material.AIR || preview.apply(dye) == null) return;
            if (accept.apply(inventory, layout.dyeSlot())) player.closeInventory();
            else draw();
        }
    }

    public void onDrag(InventoryDragEvent event) {
        for (int raw : event.getRawSlots()) {
            if (raw < layout.size() && raw != layout.dyeSlot()) {
                event.setCancelled(true);
                return;
            }
        }
        later();
    }

    /** Gives the dye back and returns the player to the station. Runs once. */
    public void onClose(Player player) {
        if (finished) return;
        finished = true;
        ItemStack dye = inventory.getItem(layout.dyeSlot());
        inventory.clear(layout.dyeSlot());
        if (dye != null && dye.getType() != Material.AIR) {
            for (ItemStack leftover : player.getInventory().addItem(dye).values()) player.getWorld().dropItem(player.getLocation(), leftover);
        }
        Bukkit.getScheduler().runTask(SkysongCrafting.Instance(), back);
    }

    private void later() {
        Bukkit.getScheduler().runTaskLater(SkysongCrafting.Instance(), this::draw, 1L);
    }
}
