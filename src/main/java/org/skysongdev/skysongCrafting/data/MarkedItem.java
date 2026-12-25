package org.skysongdev.skysongCrafting.data;

import org.bukkit.inventory.ItemStack;

public class MarkedItem {
    int index;
    ItemStack itemStack;
    String role;

    public MarkedItem(int index, ItemStack itemStack) {
        this(index, itemStack, null);
    }

    /** @param role the assembly input role that took this item; {@code null} for other recipes */
    public MarkedItem(int index, ItemStack itemStack, String role) {
        this.index = index;
        this.itemStack = itemStack;
        this.role = role;
    }

    public int getIndex() {
        return index;
    }

    public ItemStack getItemStack() {
        return itemStack;
    }

    /** The assembly input role that took this item, for {@code role:<name>:...} placeholders; {@code null} outside assembly recipes. */
    public String getRole() {
        return role;
    }
}
