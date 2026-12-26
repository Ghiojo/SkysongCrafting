package org.skysongdev.skysongCrafting.data.recipe;

import org.bukkit.configuration.ConfigurationSection;
import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.skysongdev.skysongCrafting.data.menus.MenuLayoutParser;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

/**
 * Reads a recipe's {@code icon}: a material name, or a map like a menu button's item
 * ({@code material}, {@code item_model}, {@code custom_model_data}) so the craft button can match the resource pack.
 * The button's name and lore come from the recipe, so a {@code name} or {@code lore} inside the map is not used.
 */
public final class RecipeIcon {
    /** Shown when a recipe has no {@code icon}. */
    public static final String DEFAULT_MATERIAL = "RED_WOOL";

    private RecipeIcon() {}

    /**
     * @param recipe         the recipe file's contents
     * @param materialExists whether a Bukkit item material name exists
     * @throws IllegalArgumentException when the icon is malformed or names an unknown material
     */
    public static ItemSpec parse(ConfigurationSection recipe, Predicate<String> materialExists) {
        ItemSpec spec;
        if (recipe.isConfigurationSection("icon")) {
            spec = MenuLayoutParser.itemSpec(recipe.getConfigurationSection("icon"), "icon", materialExists);
        } else if (!recipe.contains("icon") || recipe.isString("icon")) {
            String material = recipe.getString("icon", DEFAULT_MATERIAL).trim().toUpperCase(Locale.ROOT);
            if (!materialExists.test(material)) throw new IllegalArgumentException("icon has unknown material '" + material + "'");
            spec = ItemSpec.of(material, null);
        } else {
            throw new IllegalArgumentException("icon must be a material or a map with material, item_model and custom_model_data");
        }
        return new ItemSpec(spec.material(), null, List.of(), spec.itemModel(),
                spec.cmdFloats(), spec.cmdStrings(), spec.cmdFlags(), spec.cmdColors());
    }
}
