package org.skysongdev.skysongCrafting.data;

import org.bukkit.inventory.ItemStack;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

public class MarkedItem {
    int index;
    ItemStack itemStack;
    String role;
    ConsumptionRule rule;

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

    /** How the craft uses this input up; {@code null} when unknown (treated as consumed). */
    public ConsumptionRule getRule() {
        return rule;
    }

    public MarkedItem withRule(ConsumptionRule rule) {
        this.rule = rule;
        return this;
    }
}
