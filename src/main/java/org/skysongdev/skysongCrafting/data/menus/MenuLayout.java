package org.skysongdev.skysongCrafting.data.menus;

import java.util.List;
import java.util.Map;

/**
 * One file in {@code menus/}: the slots, buttons and texts of a variant station's menu.
 *
 * @param id           the file name without extension
 * @param title        MiniMessage; {@code {station}} is the station's name
 * @param rows         1 to 6
 * @param inputSlot    where the player puts the item
 * @param contentSlots where categories and options go, filled in order
 * @param filler       every slot nothing else uses; {@code null} leaves them empty (still locked)
 * @param buttons      by name: back, previous, page, next (with slots) and nothing (shown in the first content slot)
 * @param states       how an option's icon shows its state
 * @param optionLore   lines added under each option's own lore, by name (locked_skill, missing_cost, current, click, one_item)
 */
public record MenuLayout(String id, String title, int rows, int inputSlot, List<Integer> contentSlots, ItemSpec filler,
                         Map<String, Button> buttons, OptionStates states, Map<String, String> optionLore,
                         Map<String, String> colorDialog, DyeMenu dyeMenu) {
    public MenuLayout {
        contentSlots = List.copyOf(contentSlots);
        buttons = Map.copyOf(buttons);
        optionLore = Map.copyOf(optionLore);
        colorDialog = Map.copyOf(colorDialog);
    }

    /**
     * The small menu where a player puts in a dye for a colour option; each player gets their own.
     *
     * @param buttons accept and back, with slots
     */
    public record DyeMenu(String title, int rows, int dyeSlot, int previewSlot, Map<String, Button> buttons, ItemSpec filler) {
        public DyeMenu {
            buttons = Map.copyOf(buttons);
        }

        public int size() {
            return rows * 9;
        }
    }

    /** A text of the colour dialog (see the menu file's {@code color_dialog}). */
    public String dialog(String name) {
        return colorDialog.getOrDefault(name, "");
    }

    /** @param slot {@code -1} for a button without a slot of its own ({@code nothing}) */
    public record Button(int slot, ItemSpec item) {}

    /**
     * @param currentGlint    whether the current look gets the enchantment glint
     * @param lockedNameColor a MiniMessage tag put before a locked option's name, such as {@code <red>}
     * @param lockedIcon      an item shown instead of a locked option's preview; {@code null} keeps the preview
     */
    public record OptionStates(boolean currentGlint, String lockedNameColor, ItemSpec lockedIcon) {}

    public int size() {
        return rows * 9;
    }

    public Button button(String name) {
        return buttons.get(name);
    }

    /** A line of {@link #optionLore()}; empty text when the file turned it off with {@code ""}. */
    public String lore(String name) {
        return optionLore.getOrDefault(name, "");
    }
}
