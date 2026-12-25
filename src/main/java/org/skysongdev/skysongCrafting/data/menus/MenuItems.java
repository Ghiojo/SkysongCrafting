package org.skysongdev.skysongCrafting.data.menus;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.skysongdev.skysongCrafting.SkysongCrafting;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Builds the items of a {@link MenuLayout} (needs a running server). */
public final class MenuItems {
    private MenuItems() {}

    /**
     * @param placeholders {@code {key}} in the name and lore is replaced by the value, escaped as plain text
     */
    public static ItemStack build(ItemSpec spec, Map<String, String> placeholders) {
        Material material = Material.matchMaterial(spec.material());
        ItemStack item = new ItemStack(material == null ? Material.STONE : material);
        ItemMeta meta = item.getItemMeta();
        if (meta == null) return item;
        MiniMessage mm = SkysongCrafting.GetMM();
        if (spec.name() != null) meta.displayName(text(mm, spec.name(), placeholders));
        if (!spec.lore().isEmpty()) {
            List<Component> lore = new ArrayList<>();
            for (String line : spec.lore()) lore.add(text(mm, line, placeholders));
            meta.lore(lore);
        }
        if (spec.itemModel() != null) meta.setItemModel(NamespacedKey.fromString(spec.itemModel()));
        if (spec.hasCustomModelData()) {
            CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
            cmd.setFloats(spec.cmdFloats());
            cmd.setStrings(spec.cmdStrings());
            cmd.setFlags(spec.cmdFlags());
            List<Color> colors = new ArrayList<>();
            for (int rgb : spec.cmdColors()) colors.add(Color.fromRGB(rgb));
            cmd.setColors(colors);
            meta.setCustomModelDataComponent(cmd);
        }
        item.setItemMeta(meta);
        return item;
    }

    /** MiniMessage with {@code {key}} placeholders, without the italics lore and names get by default. */
    public static Component text(MiniMessage mm, String written, Map<String, String> placeholders) {
        String filled = written;
        for (Map.Entry<String, String> p : placeholders.entrySet()) {
            filled = filled.replace("{" + p.getKey() + "}", mm.escapeTags(p.getValue()));
        }
        return mm.deserialize(filled).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
