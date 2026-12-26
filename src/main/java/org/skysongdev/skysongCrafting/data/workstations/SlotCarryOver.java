package org.skysongdev.skysongCrafting.data.workstations;

import java.util.ArrayList;
import java.util.List;

/**
 * Where the items left in a placed workstation's menu go when the menu is rebuilt (after {@code /sc reload}).
 * Items keep their order and their kind of slot: ingredients fill the new input slots, results fill the new
 * output slots. Whatever doesn't fit, for example after a 5x5 workbench became a 3x3 smelter, is a leftover.
 * Generic so it can be tested without Bukkit items.
 */
public final class SlotCarryOver {

    /** One item and the slot it goes to. */
    public record Placement<T>(int slot, T item) {}

    public record Plan<T>(List<Placement<T>> placements, List<T> leftovers) {}

    private SlotCarryOver() {}

    /**
     * @param inputs the items in the old input slots, in slot order, empty slots left out
     * @param outputs the items in the old output slots, in slot order, empty slots left out
     */
    public static <T> Plan<T> plan(List<T> inputs, List<T> outputs, List<Integer> newInputSlots, List<Integer> newOutputSlots) {
        List<Placement<T>> placements = new ArrayList<>();
        List<T> leftovers = new ArrayList<>();
        fill(inputs, newInputSlots, placements, leftovers);
        fill(outputs, newOutputSlots, placements, leftovers);
        return new Plan<>(List.copyOf(placements), List.copyOf(leftovers));
    }

    private static <T> void fill(List<T> items, List<Integer> slots, List<Placement<T>> placements, List<T> leftovers) {
        for (int i = 0; i < items.size(); i++) {
            if (i < slots.size()) placements.add(new Placement<>(slots.get(i), items.get(i)));
            else leftovers.add(items.get(i));
        }
    }
}
