package org.skysongdev.skysongCrafting.utils;

import org.bukkit.event.inventory.InventoryAction;
import org.skysongdev.skysongCrafting.SkysongCrafting;

import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;

import static org.bukkit.plugin.java.JavaPlugin.getPlugin;

public abstract class Constants {
    public static final String NEXT_CRAFT = "NEXT_CRAFT";
    public static final String PREV_CRAFT = "PREV_CRAFT";
    public static final String CRAFT = "CRAFT";
    /** The SkysongItems string tag that holds an item's ingredient id, lowercase. */
    public static final String CRAFTING_KEY_STRING = SkysongCrafting.Instance().getConfig().getString("crafting_key", "material_id").toLowerCase(java.util.Locale.ROOT);

    /** The SkysongItems string_array tag the constituents step writes (registered by SkysongCrafting). */
    public static final String CONSTITUENTS_KEY = SkysongCrafting.Instance().getConfig().getString("constituents_key", "constituents").toLowerCase(java.util.Locale.ROOT);

    public static final Path RESOURCES_PATH = Path.of(getPlugin(SkysongCrafting.class).getDataFolder().getPath());
    public static final Path OUTPUT_PATH = RESOURCES_PATH.resolve("output");
    public static final Path TAGS_PATH = RESOURCES_PATH.resolve("tags");
    /** Tier ladders: which skill level each ingredient needs, shared by assembly recipes. */
    public static final Path TIERS_PATH = RESOURCES_PATH.resolve("tiers");
    /** Menu layouts of variant stations. */
    public static final Path MENUS_PATH = RESOURCES_PATH.resolve("menus");
    /** Variant sets: the looks variant stations offer. */
    public static final Path VARIANTS_PATH = RESOURCES_PATH.resolve("variants");
    public static final Path RECIPES_PATH = RESOURCES_PATH.resolve("recipes");
    public static final Path WORKSTATIONS_PATH = RESOURCES_PATH.resolve("workstations.yml");
    /** Optional: recipe tag groups and tags by recipe id. */
    public static final Path RECIPE_TAGS_PATH = RESOURCES_PATH.resolve("recipe_tags.yml");

    public static final String PLUGIN_TAG = "<dark_gray>[<gold>SkysongCrafting<dark_gray>] <reset>";

    public static final ArrayList<InventoryAction> UPDATING_INVENTORY_ACTIONS = new ArrayList<InventoryAction>() {{
        add(InventoryAction.PLACE_ALL);
        add(InventoryAction.PLACE_SOME);
        add(InventoryAction.PLACE_ONE);
        add(InventoryAction.SWAP_WITH_CURSOR);
        add(InventoryAction.HOTBAR_SWAP);
        add(InventoryAction.DROP_ALL_CURSOR);
        add(InventoryAction.DROP_ONE_CURSOR);
        add(InventoryAction.PICKUP_ONE);
        add(InventoryAction.PICKUP_SOME);
        add(InventoryAction.PICKUP_ALL);
        add(InventoryAction.COLLECT_TO_CURSOR);
        add(InventoryAction.MOVE_TO_OTHER_INVENTORY);
    }};

    /**
     * Finds a YAML file by base name in {@code directory}, accepting both {@code .yml} and {@code .yaml}.
     * Returns {@code null} if neither exists.
     */
    public static File resolveYamlFile(Path directory, String baseName) {
        File yml = directory.resolve(baseName + ".yml").toFile();
        if (yml.isFile()) return yml;
        File yaml = directory.resolve(baseName + ".yaml").toFile();
        if (yaml.isFile()) return yaml;
        return null;
    }
}
