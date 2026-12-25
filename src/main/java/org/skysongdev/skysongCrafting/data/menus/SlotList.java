package org.skysongdev.skysongCrafting.data.menus;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Reads slot lists such as {@code "12-16,21-25"} (pure, so it can be tested). */
public final class SlotList {
    private SlotList() {}

    /**
     * @param size the menu's slot count; every slot must be below it
     * @return the slots in written order
     * @throws IllegalArgumentException for a malformed entry, a slot out of range or a slot listed twice
     */
    public static List<Integer> parse(String written, int size) {
        if (written == null || written.isBlank()) throw new IllegalArgumentException("is empty");
        Set<Integer> slots = new LinkedHashSet<>();
        for (String part : written.split(",")) {
            String entry = part.trim();
            if (entry.isEmpty()) continue;
            int from;
            int to;
            try {
                int dash = entry.indexOf('-', 1);
                if (dash < 0) {
                    from = to = Integer.parseInt(entry);
                } else {
                    from = Integer.parseInt(entry.substring(0, dash).trim());
                    to = Integer.parseInt(entry.substring(dash + 1).trim());
                }
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("'" + entry + "' is not a slot or a range such as 12-16");
            }
            if (from > to) throw new IllegalArgumentException("range '" + entry + "' goes backwards");
            for (int slot = from; slot <= to; slot++) {
                checkSlot(slot, size, entry);
                if (!slots.add(slot)) throw new IllegalArgumentException("slot " + slot + " is listed twice");
            }
        }
        if (slots.isEmpty()) throw new IllegalArgumentException("is empty");
        return new ArrayList<>(slots);
    }

    static void checkSlot(int slot, int size, String what) {
        if (slot < 0 || slot >= size) {
            throw new IllegalArgumentException("slot " + slot + " (" + what + ") is outside the menu (0-" + (size - 1) + ")");
        }
    }
}
