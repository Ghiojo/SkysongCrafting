package org.skysongdev.skysongCrafting;

import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;
import org.skysongdev.skysongCrafting.api.RecipeTags;
import org.skysongdev.skysongCrafting.api.Recipes;
import org.skysongdev.skysongCrafting.api.SkysongCraftingApi;
import org.skysongdev.skysongCrafting.api.Workstations;
import org.skysongdev.skysongCrafting.apiimpl.RecipeTagsImpl;
import org.skysongdev.skysongCrafting.apiimpl.RecipesImpl;
import org.skysongdev.skysongCrafting.apiimpl.SkysongCraftingApiImpl;
import org.skysongdev.skysongCrafting.commands.SkysongCraftingCommand;
import org.skysongdev.skysongCrafting.data.database.Database;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;
import org.skysongdev.skysongCrafting.integration.brewing.BrewingIntegration;
import org.skysongdev.skysongCrafting.data.yield.YieldSettings;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationService;
import org.skysongdev.skysongCrafting.listeners.GUIListener;
import org.skysongdev.skysongCrafting.listeners.RandomIdListener;
import org.skysongdev.skysongCrafting.listeners.SkysongItemsRegistrationListener;
import org.skysongdev.skysongCrafting.listeners.WorkstationListener;
import org.skysongdev.skysongCrafting.utils.Constants;
import org.skysongdev.skysongCrafting.utils.GUIUtils;
import org.skysongdev.skysongCrafting.utils.Utils;
import org.skysongdev.skysongCrafting.utils.YamlParsingUtils;

import java.io.*;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.sql.SQLException;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import static org.skysongdev.skysongCrafting.utils.Constants.RECIPES_PATH;
import static org.skysongdev.skysongCrafting.utils.Constants.RECIPE_TAGS_PATH;

public final class SkysongCrafting extends JavaPlugin {
    public static SkysongCrafting instance;
    private Database database;
    public Database getDatabase(){ return database; }
    public Constants constants;

    public SkysongCraftingCommand skysongCraftingCommand = new SkysongCraftingCommand();

    public static SkysongCrafting Instance(){
        if(instance == null) {
            instance = new SkysongCrafting();
        }
        return instance;
    }

    private MiniMessage miniMessage;

    public static MiniMessage GetMM(){
        SkysongCrafting instance = Instance();
        if(instance.miniMessage == null) {
            instance.miniMessage = MiniMessage.miniMessage();
        }
        return instance.miniMessage;
    }

    @Override
    public void onEnable() {
        // Plugin startup logic
        instance = this;
        Utils.Instance();
        GUIUtils.Instance();
        constants = new Constants() {};
        saveDefaultConfig();
        initializeDefaultResources();
        InitializeDatabase();
        InitializeFiles();
        InitializeCommands();
        AssignListeners();
        try{
            database.dumpWorkstationData();
        }catch(SQLException e){
            Bukkit.getLogger().warning("[SkysongCrafting] Unable to load workstations from database!");
            e.printStackTrace();
        }
        // Workstations stays registered on its own for plugins built against API 1.0.0.
        Workstations workstations = new WorkstationService();
        getServer().getServicesManager().register(Workstations.class, workstations, this, ServicePriority.Normal);
        Recipes recipes = new RecipesImpl();
        RecipeTags recipeTags = new RecipeTagsImpl();
        getServer().getServicesManager().register(Recipes.class, recipes, this, ServicePriority.Normal);
        getServer().getServicesManager().register(RecipeTags.class, recipeTags, this, ServicePriority.Normal);
        getServer().getServicesManager().register(SkysongCraftingApi.class, new SkysongCraftingApiImpl(workstations, recipes, recipeTags), this, ServicePriority.Normal);

        getLogger().info("Loaded " + Utils.Instance().getWorkstationTypes().size() + " workstation type(s), "
                + Utils.getWorkstationReferences().size() + " placed workstation(s), "
                + Utils.Instance().getShapedRecipeMap().size() + " shaped and "
                + Utils.Instance().getShapelessRecipeMap().size() + " shapeless recipe key(s).");
    }

    public void InitializeDatabase(){
        try{
            this.database = new Database(
                    getConfig().getString("database.host"),
                    getConfig().getString("database.port"),
                    getConfig().getString("database.user"),
                    getConfig().getString("database.password"),
                    getConfig().getString("database.database_name"));
            database.initializeDatabase();
        }catch(SQLException e){
            Bukkit.getLogger().warning("[SkysongCrafting] Unable to connect to database and create tables!");
            e.printStackTrace();
        }
    }

    public void InitializeFiles(){
        loadYieldSettings();
        YamlParsingUtils.InstanceTags();
        YamlParsingUtils.loadTierLadders();
        YamlParsingUtils.loadMenuLayouts();
        YamlParsingUtils.loadVariantSets();
        YamlParsingUtils.initializeWorkbenches();
        initializeRecipes();
    }

    public void initializeRecipes(){
        Utils.Instance().getShapedRecipeMap().clear();
        Utils.Instance().getShapelessRecipeMap().clear();
        Utils.Instance().getAssemblyRecipes().clear();
        // The tags SkysongCrafting registers with SkysongItems; random_id outputs add theirs while loading.
        Utils.Instance().getRequiredStringTags().clear();
        Utils.Instance().getRequiredStringTags().add(Constants.CRAFTING_KEY_STRING);
        RecipeCatalog.Builder catalog = new RecipeCatalog.Builder(loadRecipeTagIndex());
        for(File file : RECIPES_PATH.resolve("shaped").toFile().listFiles()){
            loadRecipeFileSafely(file, catalog);
        }
        for(File file : RECIPES_PATH.resolve("shapeless").toFile().listFiles()){
            loadRecipeFileSafely(file, catalog);
        }
        for(File file : RECIPES_PATH.resolve("smelting").toFile().listFiles()){
            loadRecipeFileSafely(file, catalog);
        }
        // Added after the first three folders, so servers that already have recipes/ may not have it yet.
        File assembly = RECIPES_PATH.resolve("assembly").toFile();
        if(!assembly.isDirectory() && !assembly.mkdirs()){
            getLogger().warning("Could not create the recipes/assembly folder.");
        }
        File[] assemblyFiles = assembly.listFiles();
        if(assemblyFiles != null){
            for(File file : assemblyFiles){
                loadRecipeFileSafely(file, catalog);
            }
        }
        RecipeCatalog.publish(catalog.build());
    }

    /** Reads config.yml's yield section again; missing keys use the defaults, so older config files work unchanged. */
    private void loadYieldSettings(){
        reloadConfig();
        FileConfiguration config = getConfig();
        YieldSettings.setCurrent(YieldSettings.parse(config.get("yield.rounding"), config.get("yield.min_amount"),
                config.get("yield.max_multiplier"), getLogger()::warning));
    }

    /** Reads the optional recipe_tags.yml; no file means no groups and no tags by recipe id. */
    private RecipeTagIndex loadRecipeTagIndex(){
        File file = RECIPE_TAGS_PATH.toFile();
        if(!file.isFile()) return RecipeTagIndex.EMPTY;
        YamlConfiguration yaml = new YamlConfiguration();
        // Tags and recipe ids may contain dots, so dots must not split keys into paths.
        yaml.options().pathSeparator('\u0000');
        try {
            yaml.load(file);
        } catch (IOException | org.bukkit.configuration.InvalidConfigurationException e) {
            getLogger().warning("recipe_tags.yml could not be read (" + e.getMessage() + "). No recipe tag groups or tags by recipe id are loaded.");
            return RecipeTagIndex.EMPTY;
        }
        return RecipeTagIndex.parse(sectionMap(yaml, "groups"), sectionMap(yaml, "by_recipe"), getLogger()::warning);
    }

    private Map<String, Object> sectionMap(YamlConfiguration yaml, String key){
        if(!yaml.contains(key)) return null;
        ConfigurationSection section = yaml.getConfigurationSection(key);
        if(section == null){
            getLogger().warning("recipe_tags.yml: '" + key + "' must be a map. Ignored.");
            return null;
        }
        Map<String, Object> values = new LinkedHashMap<>();
        for(String child : section.getKeys(false)) values.put(child, section.get(child));
        return values;
    }

    private void loadRecipeFileSafely(File file, RecipeCatalog.Builder catalog){
        try {
            YamlParsingUtils.initializeRecipeInstance(file, catalog);
        } catch (Exception e) {
            getLogger().warning("Failed to load recipe file '" + file.getName() + "': " + e);
        }
    }

    public void InitializeCommands(){
        getCommand("sc").setExecutor(skysongCraftingCommand);
    }

    public void AssignListeners(){
        getServer().getPluginManager().registerEvents(new GUIListener(), this);
        getServer().getPluginManager().registerEvents(new RandomIdListener(), this);
        getServer().getPluginManager().registerEvents(new WorkstationListener(), this);
        getServer().getPluginManager().registerEvents(new SkysongItemsRegistrationListener(), this);
        BrewingIntegration.enableIfInstalled(this);
    }

    public void initializeDefaultResources() {
        File dataFolder = getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            getLogger().warning("Could not create the data folder: " + dataFolder.getPath());
            return;
        }

        // Items are no longer kept here: outputs use SkysongItems' saved items (/si saveitem).
        String[] prefixes = new String[] {
                "output/",
                "tags/",
                "tiers/",
                "menus/",
                "variants/",
                "recipes/",
                "workstations.yml",
                "recipe_tags.yml"
        };

        try {
            URL codeLocation = getClass().getProtectionDomain().getCodeSource().getLocation();
            Path codePath = Paths.get(codeLocation.toURI());

            // Decide which defaults to skip because the server already has them
            java.util.Set<String> skipPrefixes = new java.util.HashSet<>();
            for (String p : prefixes) {
                Path target = dataFolder.toPath().resolve(p).normalize();
                try {
                    if (p.endsWith("/")) {
                        // Folders are skipped when they already contain any file (at any depth)
                        if (Files.exists(target) && Files.isDirectory(target)) {
                            try (java.util.stream.Stream<Path> s = Files.walk(target)) {
                                boolean hasAnyFile = s.anyMatch(path -> !Files.isDirectory(path));
                                if (hasAnyFile) skipPrefixes.add(p);
                            }
                        }
                    } else {
                        // Single files are only skipped when that file itself already exists.
                        // (Previously any file in the data folder caused the skip, and config.yml is always
                        // there after saveDefaultConfig(), so workstations.yml was never copied.)
                        if (Files.exists(target)) skipPrefixes.add(p);
                    }
                } catch (IOException e) {
                    getLogger().warning("Error checking existing resources in " + target + ": " + e.getMessage());
                }
            }

            if (Files.isDirectory(codePath)) {
                for (String prefix : prefixes) {
                    if (skipPrefixes.contains(prefix)) continue;
                    Path src = codePath.resolve(prefix);
                    if (!Files.exists(src)) continue;
                    Files.walk(src).forEach(sourcePath -> {
                        try {
                            Path relative = src.relativize(sourcePath);
                            Path target = dataFolder.toPath().resolve(prefix).resolve(relative).normalize();
                            if (Files.isDirectory(sourcePath)) {
                                Files.createDirectories(target);
                            } else {
                                if (!Files.exists(target)) {
                                    Files.createDirectories(target.getParent());
                                    Files.copy(sourcePath, target);
                                }
                            }
                        } catch (IOException e) {
                            getLogger().warning("Error copying resource " + sourcePath + ": " + e.getMessage());
                        }
                    });
                }
            } else {
                try (JarFile jar = new JarFile(codePath.toFile())) {
                    Enumeration<JarEntry> entries = jar.entries();
                    while (entries.hasMoreElements()) {
                        JarEntry entry = entries.nextElement();
                        String name = entry.getName();
                        for (String p : prefixes) {
                            if (skipPrefixes.contains(p)) continue;
                            if (name.equals(p) || name.startsWith(p)) {
                                File outFile = new File(dataFolder, name);
                                if (entry.isDirectory()) {
                                    if (!outFile.exists()) outFile.mkdirs();
                                } else {
                                    File parent = outFile.getParentFile();
                                    if (parent != null && !parent.exists()) parent.mkdirs();
                                    if (outFile.exists()) break; // no overwriting
                                    try (InputStream in = jar.getInputStream(entry);
                                         OutputStream out = new FileOutputStream(outFile)) {
                                        in.transferTo(out);
                                    }
                                }
                                break;
                            }
                        }
                    }
                }
            }

            getLogger().info("Default resources initialized in " + dataFolder.getPath());
        } catch (Exception e) {
            getLogger().warning("Failed to initialize default resources: " + e.getMessage());
        }
    }
}
