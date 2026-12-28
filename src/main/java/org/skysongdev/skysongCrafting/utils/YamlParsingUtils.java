package org.skysongdev.skysongCrafting.utils;

import org.skysongdev.skysongCrafting.data.menus.ItemSpec;
import org.skysongdev.skysongCrafting.data.variants.VariantSet;
import org.skysongdev.skysongCrafting.data.variants.VariantStations;
import org.skysongdev.skysongCrafting.data.variants.VariantSetParser;
import org.skysongdev.skysongCrafting.data.menus.MenuLayout;
import org.skysongdev.skysongCrafting.data.menus.MenuLayoutParser;
import org.skysongdev.skysongCrafting.data.tiers.TierLadder;
import org.skysongdev.skysongCrafting.data.tiers.TierLadderParser;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.skysongdev.skysongCrafting.GUI.WorkbenchGUIType;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.api.SkillRequirementInfo;
import org.skysongdev.skysongCrafting.data.MaterialCount;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;
import org.skysongdev.skysongCrafting.data.output.*;
import org.skysongdev.skysongCrafting.data.recipe.*;
import org.skysongdev.skysongCrafting.data.tags.IngredientTags;
import org.skysongdev.skysongCrafting.data.recipe.assembly.AssemblyRecipeInstance;
import org.skysongdev.skysongCrafting.data.recipe.assembly.AssemblyRecipeParser;
import org.skysongdev.skysongCrafting.data.recipe.assembly.Budget;
import org.skysongdev.skysongCrafting.data.recipe.assembly.BudgetParser;
import org.skysongdev.skysongCrafting.data.recipe.assembly.InputRole;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;
import org.skysongdev.skysongCrafting.data.tags.RecipeTagIndex;
import org.skysongdev.skysongCrafting.data.yield.YieldMode;
import org.skysongdev.skysongCrafting.data.workstations.Workstation;
import org.skysongdev.skysongCrafting.data.workstations.WorkstationSettings;
import org.skysongdev.skysongstats.api.Skills;

import java.io.File;
import java.nio.file.Path;
import java.util.*;

import static org.skysongdev.skysongCrafting.utils.Constants.*;
import static org.skysongdev.skysongCrafting.utils.Utils.Instance;

public class YamlParsingUtils {
    /**
     * Reads an output file.
     *
     * @param catalog the load in progress: gives the tag groups for output tags and collects the tags seen
     * @return the output, or {@code null} (after a warning) when it can't be used
     */
    public static OutputInstance parseOutputInstance(File file, OutputType type, RecipeCatalog.Builder catalog){
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        ArrayList<String> outputItems = new ArrayList<>(yaml.getStringList("output_items"));
        ArrayList<String> outputStrings = new ArrayList<>(yaml.getStringList("output_strings"));

        // output_items are SkysongItems saved items (the ids /si loaditem takes), optionally with *N.
        Set<String> savedItems = SkysongApis.items().templates().ids();
        ArrayList<TemplateItem> itemStacks = new ArrayList<>(OutputEntryParser.entries(outputItems, savedItems, file.getName(),
                SkysongCrafting.Instance().getLogger()::warning));
        if(type == OutputType.COMPOSITE){
            if(yaml.contains("output_tags")){
                SkysongCrafting.Instance().getLogger().warning("Output " + file.getName() + ": composite outputs have no entries, so 'output_tags' is ignored.");
            }
        } else {
            // output_tags runs parallel to output_items as written, like chances.
            List<TemplateItem> tagged = OutputEntryParser.withOutputTags(yaml.get("output_tags"), outputItems.size(), itemStacks,
                    catalog.tagIndex(), file.getName(), SkysongCrafting.Instance().getLogger()::warning);
            if(tagged == null) return null;
            itemStacks = new ArrayList<>(tagged);
            for(TemplateItem entry : itemStacks) catalog.noteTags(entry.outputTags());
        }

        switch (type){
            case BASIC -> {
                return new BasicOutput(itemStacks, outputStrings);
            }
            case RANDOM -> {
                // chances runs parallel to output_items as written; a skipped item must not shift the rest.
                List<Float> aligned = OutputEntryParser.alignedChances(yaml.getFloatList("chances"), outputItems.size(), itemStacks,
                        file.getName(), SkysongCrafting.Instance().getLogger()::warning);
                if(aligned == null) return null;
                ArrayList<Float> chances = new ArrayList<>(aligned);
                int lowerBoundOfRolls = yaml.getInt("rolls_lower_bound", 1);
                int upperBoundOfRolls = yaml.getInt("rolls_upper_bound", 1);
                return new RandomOutput(itemStacks, outputStrings, chances, lowerBoundOfRolls, upperBoundOfRolls);
            }
            case RANDOM_ID -> {
                // A SkysongItems string tag that SkysongCrafting registers itself (see SkysongItemsRegistrationListener).
                String idTag = yaml.getString("id_to_randomize", "").trim().toLowerCase(Locale.ROOT);
                if(idTag.isEmpty()){
                    SkysongCrafting.Instance().getLogger().warning("Output " + file.getName() + " has no 'id_to_randomize' tag. Output not loaded.");
                    return null;
                }
                Instance().getRequiredStringTags().add(idTag);
                return new RandomIdOutput(itemStacks, outputStrings, idTag);
            }
            case COMPOSITE -> {
                return CompositeOutputParser.parse(file, yaml, itemStacks, outputStrings);
            }
            default -> {
                return null;
            }
        }
    }

    /**
     * Loads tiers/*.yml (after the ingredient tags, which ladders may list). A broken file is skipped with a
     * warning; recipes that name it are then not loaded.
     */
    public static void loadTierLadders(){
        Instance().getTierLadders().clear();
        File folder = TIERS_PATH.toFile();
        if(!folder.isDirectory() && !folder.mkdirs()){
            SkysongCrafting.Instance().getLogger().warning("Could not create the tiers folder.");
            return;
        }
        File[] files = folder.listFiles();
        if(files == null) return;
        Arrays.sort(files);
        List<String> levelOrder = SkysongApis.stats().skills().levels().stream()
                .map(org.skysongdev.skysongstats.api.SkillLevel::id).toList();
        for(File file : files){
            String fileName = file.getName();
            String lower = fileName.toLowerCase(Locale.ROOT);
            if(!file.isFile() || !(lower.endsWith(".yml") || lower.endsWith(".yaml"))) continue;
            String id = fileName.substring(0, fileName.lastIndexOf('.'));
            TierLadder ladder = TierLadderParser.parse(id, YamlConfiguration.loadConfiguration(file), skillLookup(), levelOrder,
                    Instance().getTagMap(), SkysongApis.items().tags()::exists, SkysongCrafting.Instance().getLogger()::warning);
            if(ladder != null) Instance().getTierLadders().put(id, ladder);
        }
    }

    /** Loads menus/*.yml, the variant station menus. A broken file is skipped with a warning. */
    public static void loadMenuLayouts(){
        Instance().getMenuLayouts().clear();
        File folder = MENUS_PATH.toFile();
        if(!folder.isDirectory() && !folder.mkdirs()){
            SkysongCrafting.Instance().getLogger().warning("Could not create the menus folder.");
            return;
        }
        File[] files = folder.listFiles();
        if(files == null) return;
        Arrays.sort(files);
        for(File file : files){
            String fileName = file.getName();
            String lower = fileName.toLowerCase(Locale.ROOT);
            if(!file.isFile() || !(lower.endsWith(".yml") || lower.endsWith(".yaml"))) continue;
            String id = fileName.substring(0, fileName.lastIndexOf('.'));
            MenuLayout menu = MenuLayoutParser.parse(id, YamlConfiguration.loadConfiguration(file),
                    name -> Material.matchMaterial(name) != null && Material.matchMaterial(name).isItem(),
                    SkysongCrafting.Instance().getLogger()::warning);
            if(menu != null) Instance().getMenuLayouts().put(id, menu);
        }
    }

    public static void InstanceTags(){
        Instance().tagMap.clear();
        Map<String, List<String>> raw = new LinkedHashMap<>();
        File[] tagFiles = TAGS_PATH.toFile().listFiles();
        if(tagFiles == null) tagFiles = new File[0];
        Arrays.sort(tagFiles);
        for(File file : tagFiles){
            String lower = file.getName().toLowerCase(Locale.ROOT);
            if(file.isFile() && (lower.endsWith(".yml") || lower.endsWith(".yaml"))){
                YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
                String tagId = yaml.getString("tag_id", "NONE");
                List<String> items = yaml.getStringList("items");
                if(items.isEmpty()){
                    SkysongCrafting.Instance().getLogger().warning("Tag " + tagId + " is empty!");
                    continue;
                }
                if(raw.containsKey(tagId)){
                    SkysongCrafting.Instance().getLogger().warning("Tag " + tagId + " in " + file.getName()
                            + " has the same tag_id as an earlier file in tags/; this file's items replace the earlier ones.");
                }
                raw.put(tagId, items);
            }
        }
        // "#other_tag" entries stand for that tag's items, followed through tags of tags.
        for(Map.Entry<String, ArrayList<String>> tag : IngredientTags.resolve(raw, SkysongCrafting.Instance().getLogger()::warning).entrySet()){
            if(tag.getValue().isEmpty()){
                SkysongCrafting.Instance().getLogger().warning("Tag " + tag.getKey() + " has no items once its #tags are resolved.");
                continue;
            }
            Instance().tagMap.put(tag.getKey(), tag.getValue());
        }
    }

    /**
     * Loads one recipe file into the matching maps and, when at least one ingredient combination was
     * registered, into {@code catalog} for the public API.
     */
    public static void initializeRecipeInstance(File file, RecipeCatalog.Builder catalog){
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        String recipeType = yaml.getString("recipe_type", "NONE").toUpperCase();
        ItemSpec icon;
        try {
            icon = RecipeIcon.parse(yaml, m -> Material.matchMaterial(m) != null && Material.matchMaterial(m).isItem());
        } catch (IllegalArgumentException e) {
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + ": " + e.getMessage() + ". Recipe not loaded.");
            return;
        }
        String sound = CraftSound.key(yaml.getString("sound"));
        if(!sound.isEmpty() && soundMissing(sound)){
            SkysongCrafting.Instance().getLogger().warning(CraftSound.unknownWarning("Recipe " + file.getName(), sound));
            sound = "";
        }
        List<SkillRequirement> skillRequirements = readSkillRequirements(file, yaml);
        if(skillRequirements == null) return; // invalid skill or level; already warned

        OutputInstance output = loadOutput(file, yaml, catalog);
        if(output == null) return; // already warned

        List<String> tableTypes = TableTypes.parse(yaml.get("table_type"), "Recipe " + file.getName(),
                SkysongCrafting.Instance().getLogger()::warning);
        List<String> unknownTables = TableTypes.unknown(tableTypes, Instance().getWorkstationTypes().keySet());
        if(!unknownTables.isEmpty()){
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + ": table_type " + unknownTables
                    + " is not a workstations.yml key that loaded, so no workstation of that type can craft it.");
        }
        String name = yaml.getString("name", "Unnamed Recipe");
        List<RecipeCondition> conditions = RecipeConditionParser.parse(file, yaml);
        if(conditions == null) return; // malformed; already warned
        RecipeInfo info = recipeInfo(file, yaml, name, tableTypes, skillRequirements, catalog, recipeType);

        List<RecipeInstance> registered;
        switch(recipeType){
            case "SHAPED":
                registered = registerShaped(file, yaml, output, icon, name, tableTypes, sound, skillRequirements, conditions, null);
                break;
            case "SHAPED_MARKING":
                registered = registerShaped(file, yaml, output, icon, name, tableTypes, sound, skillRequirements, conditions, readMarkingPattern(yaml));
                break;
            case "SHAPELESS":
                registered = registerShapeless(file, yaml, output, icon, name, tableTypes, sound, skillRequirements, conditions, null);
                break;
            case "SHAPELESS_MARKING":
                registered = registerShapeless(file, yaml, output, icon, name, tableTypes, sound, skillRequirements, conditions, readMarkingPattern(yaml));
                break;
            case "ASSEMBLY":
                registered = registerAssembly(file, yaml, output, icon, name, tableTypes, sound, skillRequirements, conditions);
                break;
            default:
                SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " has unknown recipe_type '" + recipeType
                        + "' (expected SHAPED, SHAPELESS, SHAPED_MARKING, SHAPELESS_MARKING or ASSEMBLY). Recipe not loaded.");
                return;
        }
        if(registered.isEmpty()) return;
        boolean yieldLocked = YieldMode.parseLocked(yaml.get("yield"), output.getOutputType(), file.getName(),
                SkysongCrafting.Instance().getLogger()::warning);
        for(RecipeInstance recipe : registered){
            recipe.setInfo(info);
            recipe.setYieldLocked(yieldLocked);
        }
        catalog.add(info, SkysongCrafting.Instance().getLogger()::warning);
    }

    /**
     * The recipe as the public API reports it. {@code recipe_tags:} entries that are not valid tags are
     * warned about and skipped; the recipe still loads.
     */
    private static RecipeInfo recipeInfo(File file, YamlConfiguration yaml, String name, List<String> tableTypes,
                                         List<SkillRequirement> skillRequirements, RecipeCatalog.Builder catalog, String recipeType){
        String id = recipeId(RECIPES_PATH, file.toPath());
        Set<String> ownTags = RecipeTagIndex.parseTagList(yaml.get("recipe_tags"), "Recipe " + file.getName() + ", recipe_tags",
                SkysongCrafting.Instance().getLogger()::warning);
        Set<String> tags = catalog.recipeTags(id, ownTags);
        List<SkillRequirementInfo> skills = new ArrayList<>();
        if(!skillRequirements.isEmpty()){
            Skills statsSkills = SkysongApis.stats().skills();
            for(SkillRequirement requirement : skillRequirements) skills.add(requirement.toInfo(statsSkills));
        }
        return new RecipeInfo(id, name, TableTypes.first(tableTypes), ownTags, tags, skills, recipeType, tableTypes);
    }

    /**
     * Reads {@code skill_requirements} through the SkysongStats API. A skill must be a skills.yml id or
     * alias, nothing else. Any invalid entry refuses the whole recipe (returns {@code null}) after a warning,
     * so a recipe never becomes craftable by everyone because its requirement was dropped.
     */
    private static List<SkillRequirement> readSkillRequirements(File file, YamlConfiguration yaml){
        List<SkillRequirement> skillRequirements = new ArrayList<>();
        List<String> entries = yaml.getStringList("skill_requirements");
        if(entries.isEmpty()) return skillRequirements;
        Skills skills = SkysongApis.stats().skills();
        for(String entry : entries){
            try{
                skillRequirements.add(SkillRequirement.parse(entry, skills));
            } catch (IllegalArgumentException e){
                SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + ": " + e.getMessage() + ". Recipe not loaded.");
                return null;
            }
        }
        return skillRequirements;
    }

    /** Resolves and parses the recipe's {@code output: "type:file"}; {@code null} (after a warning) if it cannot be used. */
    private static OutputInstance loadOutput(File file, YamlConfiguration yaml, RecipeCatalog.Builder catalog){
        String[] outputString = yaml.getString("output", "NONE").split(":");
        if(outputString.length < 2 || outputString[0].isEmpty() || outputString[1].isEmpty()){
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " does not have an output string!");
            return null;
        }
        OutputType outputType;
        try {
            outputType = OutputType.valueOf(outputString[0].toUpperCase());
        } catch (IllegalArgumentException e) {
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " has unknown output type '" + outputString[0] + "' (expected basic, random, random_id or composite). Recipe not loaded.");
            return null;
        }
        File outputFile = resolveYamlFile(OUTPUT_PATH.resolve(outputString[0].toLowerCase()), outputString[1]);
        if(outputFile == null){
            String folder = outputString[0].toLowerCase(Locale.ROOT);
            // Older versions shipped the random_id example in output/randomID/, which was never read.
            String hint = outputType == OutputType.RANDOM_ID && resolveYamlFile(OUTPUT_PATH.resolve("randomID"), outputString[1]) != null
                    ? " It is in output/randomID/; random_id outputs are read from output/random_id/, so move the file there."
                    : " Expected output/" + folder + "/" + outputString[1] + ".yml or .yaml.";
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " references output '" + outputString[0] + ":" + outputString[1] + "' but no such file exists. Recipe not loaded." + hint);
            return null;
        }
        OutputInstance output = parseOutputInstance(outputFile, outputType, catalog);
        if(output == null){
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " not loaded because its output '" + outputFile.getName() + "' failed to load (see warnings above).");
            return null;
        }
        return output;
    }

    /**
     * Registers a shaped recipe under every tag combination of its pattern.
     * @param markingPattern {@code null} for a plain SHAPED recipe, the marks for SHAPED_MARKING
     * @return the instances registered; empty when the recipe was not loaded
     */
    private static List<RecipeInstance> registerShaped(File file, YamlConfiguration yaml, OutputInstance output, ItemSpec icon, String name,
                                       List<String> tableTypes, String sound, List<SkillRequirement> skillRequirements,
                                       List<RecipeCondition> conditions, ArrayList<Boolean> markingPattern){
        List<?> rows = yaml.getList("pattern");
        if(rows == null){
            SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " has no 'pattern'. Recipe not loaded.");
            return List.of();
        }
        // A pattern smaller than 5x5 is registered at every position it fits in the grid.
        List<ShapedPattern.Placement> placements = ShapedPattern.placements(rows,
                markingPattern == null ? List.of() : markingPattern, "Recipe " + file.getName(),
                SkysongCrafting.Instance().getLogger()::warning);
        if(placements == null) return List.of(); // already warned
        List<RecipeInstance> registered = new ArrayList<>();
        for (ShapedPattern.Placement placement : placements) {
            List<ConsumptionRule> slotRules = consumptionRules(placement.cells());
            List<List<String>> combinations = org.skysongdev.skysongCrafting.utils.Utils.generateTagCombinations(stripConsumption(placement.cells()));
            for (List<String> combination : combinations) {
                ArrayList<String> key = new ArrayList<>(combination);
                ShapedRecipeInstance recipe = markingPattern == null
                        ? new ShapedRecipeInstance(output, icon, name, tableTypes, sound, key, skillRequirements)
                        : new ShapedMarkingRecipeInstance(output, icon, name, tableTypes, sound, key, skillRequirements,
                                new ArrayList<>(placement.marks()));
                recipe.setSlotRules(slotRules);
                recipe.setConditions(conditions);
                recipe.setId(recipeId(RECIPES_PATH, file.toPath()));
                Instance().getShapedRecipeMap().computeIfAbsent(key, k -> new ArrayList<>()).add(recipe);
                registered.add(recipe);
            }
        }
        return registered;
    }

    /**
     * Registers a shapeless recipe under every tag combination of its inputs.
     * @param markingPattern {@code null} for a plain SHAPELESS recipe, the marks for SHAPELESS_MARKING
     * @return the instances registered; empty when the recipe was not loaded
     */
    private static List<RecipeInstance> registerShapeless(File file, YamlConfiguration yaml, OutputInstance output, ItemSpec icon, String name,
                                          List<String> tableTypes, String sound, List<SkillRequirement> skillRequirements,
                                          List<RecipeCondition> conditions, ArrayList<Boolean> markingPattern){
        ArrayList<String> inputs = new ArrayList<>(yaml.getStringList("inputs"));
        List<ConsumptionRule> inputRules = consumptionRules(inputs);
        List<List<String>> combinations = org.skysongdev.skysongCrafting.utils.Utils.generateTagCombinations(stripConsumption(inputs));
        List<RecipeInstance> registered = new ArrayList<>();

        for (List<String> combination : combinations) {
            Map<String, ConsumptionRule> rulesById = shapelessRulesById(combination, inputRules, file);
            if (rulesById == null) return registered; // conflicting rules; already warned
            ArrayList<MaterialCount> materialCounts = Instance().inputToMaterialCountList(new ArrayList<>(combination));
            materialCounts.sort(Comparator.comparing(mc -> mc.getId().toLowerCase()));

            ShapelessRecipeInstance recipe = markingPattern == null
                    ? new ShapelessRecipeInstance(materialCounts, output, icon, name, tableTypes, sound, skillRequirements)
                    : new ShapelessMarkingRecipeInstance(materialCounts, output, icon, name, tableTypes, sound, skillRequirements, markingPattern);
            recipe.setRulesById(rulesById);
            recipe.setConditions(conditions);
            recipe.setId(recipeId(RECIPES_PATH, file.toPath()));
            Instance().getShapelessRecipeMap().computeIfAbsent(materialCounts, k -> new ArrayList<>()).add(recipe);
            registered.add(recipe);
        }
        return registered;
    }

    /**
     * Registers an assembly recipe: one instance, matched by its {@code inputs} roles instead of a key.
     * @return the instance registered; empty when the recipe was not loaded
     */
    private static List<RecipeInstance> registerAssembly(File file, YamlConfiguration yaml, OutputInstance output, ItemSpec icon, String name,
                                                         List<String> tableTypes, String sound, List<SkillRequirement> skillRequirements,
                                                         List<RecipeCondition> conditions){
        List<InputRole> roles = AssemblyRecipeParser.parseRoles(yaml.getConfigurationSection("inputs"), Instance().getTagMap(),
                file.getName(), SkysongCrafting.Instance().getLogger()::warning);
        if(roles == null) return List.of(); // already warned
        Set<String> roleNames = new LinkedHashSet<>();
        for(InputRole role : roles) roleNames.add(role.name());
        List<Budget> budgets = BudgetParser.parse(yaml.getConfigurationSection("budgets"), roleNames, skillLookup(),
                SkysongApis.items().tags()::exists, file.getName(), SkysongCrafting.Instance().getLogger()::warning);
        if(budgets == null) return List.of(); // already warned
        List<TierLadder> tiers = new ArrayList<>();
        for(String ladderId : yaml.getStringList("tiers")){
            TierLadder ladder = Instance().getTierLadders().get(ladderId.trim());
            if(ladder == null){
                SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + ": 'tiers' names '" + ladderId
                        + "', but tiers/ has no loaded ladder with that name. Recipe not loaded.");
                return List.of();
            }
            tiers.add(ladder);
        }
        AssemblyRecipeInstance recipe = new AssemblyRecipeInstance(output, icon, name, tableTypes, sound, skillRequirements,
                roles, yaml.getInt("priority", 0), budgets, tiers);
        recipe.setConditions(conditions);
        recipe.setId(recipeId(RECIPES_PATH, file.toPath()));
        Instance().addAssemblyRecipe(recipe);
        return List.of(recipe);
    }

    /** Whether a sound key names no Minecraft sound (checked once while loading, not on every craft). */
    private static boolean soundMissing(String key){
        NamespacedKey namespaced = NamespacedKey.fromString(key, null);
        return namespaced == null || org.bukkit.Registry.SOUND_EVENT.get(namespaced) == null;
    }

    /** Skills and levels by skills.yml id, alias or name, as recipes write them. */
    private static BudgetParser.SkillLookup skillLookup(){
        Skills skills = SkysongApis.stats().skills();
        return new BudgetParser.SkillLookup(
                written -> skills.find(written).map(org.skysongdev.skysongstats.api.Skill::id),
                written -> skills.levels().stream()
                        .filter(level -> level.id().equalsIgnoreCase(written) || level.name().equalsIgnoreCase(written))
                        .map(org.skysongdev.skysongstats.api.SkillLevel::id).findFirst());
    }

    /**
     * The recipe's public id: its file's path under the recipes folder, '/'-joined, without the
     * .yml/.yaml extension, such as {@code shaped/iron_sword}.
     */
    static String recipeId(Path recipesRoot, Path file){
        Path relative = recipesRoot.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize());
        StringJoiner id = new StringJoiner("/");
        for(Path part : relative) id.add(part.toString());
        String joined = id.toString();
        String lower = joined.toLowerCase(Locale.ROOT);
        if(lower.endsWith(".yml")) return joined.substring(0, joined.length() - 4);
        if(lower.endsWith(".yaml")) return joined.substring(0, joined.length() - 5);
        return joined;
    }

    /** One {@link ConsumptionRule} per ingredient token, in order. */
    static List<ConsumptionRule> consumptionRules(List<String> tokens){
        List<ConsumptionRule> rules = new ArrayList<>();
        for(String token : tokens) rules.add(ConsumptionRule.parse(token));
        return rules;
    }

    /** The ingredient tokens without their consumption suffixes (tags and *N counts untouched). */
    static ArrayList<String> stripConsumption(List<String> tokens){
        ArrayList<String> stripped = new ArrayList<>();
        for(String token : tokens) stripped.add(ConsumptionRule.strip(token));
        return stripped;
    }

    /**
     * Shapeless rules are per crafting id: every slot holding that id is consumed the same way.
     * Returns {@code null} (after a warning) when the same id is listed with two different rules.
     */
    static Map<String, ConsumptionRule> shapelessRulesById(List<String> combination, List<ConsumptionRule> rules, File file){
        Map<String, ConsumptionRule> byId = new HashMap<>();
        for(int i = 0; i < combination.size(); i++){
            String id = combination.get(i).split("\\*", 2)[0].trim().toLowerCase(Locale.ROOT);
            if(id.isEmpty()) continue;
            ConsumptionRule rule = i < rules.size() ? rules.get(i) : ConsumptionRule.CONSUME_ONE;
            ConsumptionRule existing = byId.get(id);
            if(existing != null && !existing.equals(rule)){
                SkysongCrafting.Instance().getLogger().warning("Recipe " + file.getName() + " lists ingredient '" + id
                        + "' twice with different consumption rules (" + existing + " and " + rule
                        + "). In a shapeless recipe every slot of the same ingredient is consumed the same way. Recipe not loaded.");
                return null;
            }
            byId.put(id, rule);
        }
        return byId;
    }

    /**
     * Reads {@code marking_pattern} either as a flat list of booleans or, like {@code pattern},
     * as a list of rows; rows are flattened in order.
     */
    static ArrayList<Boolean> readMarkingPattern(YamlConfiguration yaml){
        ArrayList<Boolean> marks = new ArrayList<>();
        List<?> raw = yaml.getList("marking_pattern");
        if(raw == null) return marks;
        for(Object entry : raw){
            if(entry instanceof List<?> row){
                for(Object cell : row) marks.add(Boolean.TRUE.equals(cell) || "true".equalsIgnoreCase(String.valueOf(cell)));
            } else {
                marks.add(Boolean.TRUE.equals(entry) || "true".equalsIgnoreCase(String.valueOf(entry)));
            }
        }
        return marks;
    }

    /** A VARIANT station: its menu must have loaded, or the station is not loaded. */
    private static Workstation variantStation(YamlConfiguration config, String key, String name, String icon){
        String menuId = config.getString(key + ".menu", "variant_default");
        MenuLayout menu = Instance().getMenuLayouts().get(menuId);
        if(menu == null){
            SkysongCrafting.Instance().getLogger().warning("workstations.yml '" + key + "': menu '" + menuId
                    + "' isn't a loaded file in menus/. Workstation not loaded.");
            return null;
        }
        // A set's own table_type chooses the station; variant_sets can only add more.
        List<VariantSet> sets = VariantStations.setsFor(key, config.getStringList(key + ".variant_sets"),
                Instance().getVariantSets(), SkysongCrafting.Instance().getLogger()::warning);
        if(sets.isEmpty()){
            SkysongCrafting.Instance().getLogger().warning("workstations.yml '" + key + "': no variant set offers anything here"
                    + " (none has it in table_type, and it lists none in variant_sets). The station shows nothing.");
        }
        return new Workstation(name, icon, WorkbenchGUIType.VARIANT, key, menu, sets);
    }

    /** Loads variants/*.yml (after ingredient tags). A broken set is skipped with a warning. */
    public static void loadVariantSets(){
        Instance().getVariantSets().clear();
        File folder = VARIANTS_PATH.toFile();
        if(!folder.isDirectory() && !folder.mkdirs()){
            SkysongCrafting.Instance().getLogger().warning("Could not create the variants folder.");
            return;
        }
        File[] files = folder.listFiles();
        if(files == null) return;
        Arrays.sort(files);
        Skills skills = SkysongApis.stats().skills();
        for(File file : files){
            String fileName = file.getName();
            String lower = fileName.toLowerCase(Locale.ROOT);
            if(!file.isFile() || !(lower.endsWith(".yml") || lower.endsWith(".yaml"))) continue;
            String id = fileName.substring(0, fileName.lastIndexOf('.'));
            VariantSet set = VariantSetParser.parse(id, YamlConfiguration.loadConfiguration(file), Instance().getTagMap(),
                    entry -> SkillRequirement.parse(entry, skills),
                    material -> Material.matchMaterial(material) != null && Material.matchMaterial(material).isItem(),
                    SkysongCrafting.Instance().getLogger()::warning);
            if(set != null) Instance().getVariantSets().put(id, set);
        }
    }

    public static void initializeWorkbenches(){
        org.skysongdev.skysongCrafting.utils.Utils.Instance().getWorkstationTypes().clear();
        File file = WORKSTATIONS_PATH.toFile();
        YamlConfiguration config = YamlConfiguration.loadConfiguration(file);
        if(!WORKSTATIONS_PATH.toFile().exists())
            Bukkit.getLogger().warning("[SkysongCrafting] workstations.yml file does not exist!");
        Set<String> keys = config.getKeys(false);

        for (String key : keys) {
            String name = config.getString(key + ".name", key);
            // A bad icon or gui_layout falls back with a warning instead of stopping the reload.
            String icon = WorkstationSettings.icon(key, config.getString(key + ".icon"),
                    material -> Material.matchMaterial(material) != null && Material.matchMaterial(material).isItem(),
                    SkysongCrafting.Instance().getLogger()::warning);
            WorkbenchGUIType guiType = WorkstationSettings.layout(key, config.getString(key + ".gui_layout"),
                    SkysongCrafting.Instance().getLogger()::warning);
            Workstation workstation;
            if(guiType == WorkbenchGUIType.VARIANT){
                workstation = variantStation(config, key, name, icon);
                if(workstation == null) continue; // already warned
            } else {
                workstation = new Workstation(name, icon, guiType, key);
            }
            Instance().getWorkstationTypes().put(key, workstation);
        }
        checkVariantSets();
    }

    /** Warns about variant sets that no station shows, so a forgotten or mistyped table_type is noticed. */
    private static void checkVariantSets(){
        List<String> variantStations = new ArrayList<>();
        List<String> otherStations = new ArrayList<>();
        Set<String> offered = new java.util.HashSet<>();
        for(Map.Entry<String, Workstation> entry : Instance().getWorkstationTypes().entrySet()){
            Workstation station = entry.getValue();
            if(station.getGui() != null && station.getGui().getGuiType() == WorkbenchGUIType.VARIANT){
                variantStations.add(entry.getKey());
                for(VariantSet set : station.getVariantSets()) offered.add(set.id());
            } else {
                otherStations.add(entry.getKey());
            }
        }
        VariantStations.checkSets(Instance().getVariantSets().values(), variantStations, otherStations, offered,
                SkysongCrafting.Instance().getLogger()::warning);
    }
}
