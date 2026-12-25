package org.skysongdev.skysongCrafting.data.menus;

import java.util.List;

/**
 * A menu item as a file writes it, so buttons can match a resource pack:
 * <pre>
 *   { material: ARROW, name: "&lt;green&gt;Next page", lore: ["..."], item_model: "skysong:arrow_right",
 *     custom_model_data: { floats: [1], strings: ["next"], flags: [], colors: [] } }
 * </pre>
 * Names and lore are MiniMessage and may hold {@code {placeholders}} the menu fills in.
 */
public record ItemSpec(String material, String name, List<String> lore, String itemModel,
                       List<Float> cmdFloats, List<String> cmdStrings, List<Boolean> cmdFlags, List<Integer> cmdColors) {
    public ItemSpec {
        lore = List.copyOf(lore);
        cmdFloats = List.copyOf(cmdFloats);
        cmdStrings = List.copyOf(cmdStrings);
        cmdFlags = List.copyOf(cmdFlags);
        cmdColors = List.copyOf(cmdColors);
    }

    public static ItemSpec of(String material, String name) {
        return new ItemSpec(material, name, List.of(), null, List.of(), List.of(), List.of(), List.of());
    }

    public boolean hasCustomModelData() {
        return !cmdFloats.isEmpty() || !cmdStrings.isEmpty() || !cmdFlags.isEmpty() || !cmdColors.isEmpty();
    }
}
