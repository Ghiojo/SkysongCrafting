package org.skysongdev.skysongCrafting.data.variants;

import org.bukkit.configuration.ConfigurationSection;
import org.skysongdev.skysongCrafting.data.output.steps.CMDStep;
import org.skysongdev.skysongCrafting.data.output.steps.FetchStep;
import org.skysongdev.skysongCrafting.data.output.steps.ModelStep;
import org.skysongdev.skysongCrafting.data.output.steps.OutputStep;
import org.skysongdev.skysongCrafting.data.output.steps.TagStep;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;
import org.skysongdev.skysongCrafting.data.recipe.TableTypes;
import org.skysongdev.skysongCrafting.utils.CompositeOutputParser;
import org.skysongdev.skysongCrafting.utils.RecipeConditionParser;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Reads one {@code variants/} file. A malformed set-level key skips the whole set; a malformed category or
 * option skips only that entry. Each is logged naming the file and entry.
 */
public final class VariantSetParser {
    private VariantSetParser() {}

    /**
     * @param tags           ingredient tags by id, already resolved, for {@code #tag} in accepts and costs
     * @param skills         reads one {@code skill:level} entry; throws {@link IllegalArgumentException} when invalid
     * @param materialExists whether a Bukkit material name exists, for category icons
     */
    public static VariantSet parse(String id, ConfigurationSection yaml, Map<String, ? extends List<String>> tags,
                                   Function<String, SkillRequirement> skills, Predicate<String> materialExists,
                                   Consumer<String> warnings) {
        String prefix = "Variant set variants/" + id;
        try {
            List<String> accepts = yaml.getStringList("accepts");
            if (accepts.isEmpty()) throw new IllegalArgumentException("needs 'accepts' (crafting ids or #tags)");
            Set<String> ids = new LinkedHashSet<>();
            for (String entry : accepts) ids.addAll(expand(entry, tags, "'accepts'"));
            List<RecipeCondition> where = RecipeConditionParser.parseWhere(yaml.getMapList("where"), prefix, warnings);
            if (where == null) throw new IllegalArgumentException("its 'where' checks can't be read");
            List<SkillRequirement> setSkills = new ArrayList<>();
            for (String entry : yaml.getStringList("skill_requirements")) setSkills.add(skills.apply(entry));
            boolean showLocked = yaml.getBoolean("show_locked", true);
            List<String> tableTypes = readTableTypes(yaml, prefix, warnings);
            Object rawOrder = yaml.get("order");
            int order = 0;
            if (rawOrder != null) {
                if (!(rawOrder instanceof Integer number)) throw new IllegalArgumentException("'order' must be a whole number, got '" + rawOrder + "'");
                order = number;
            }

            ConfigurationSection categories = yaml.getConfigurationSection("categories");
            if (categories == null || categories.getKeys(false).isEmpty()) throw new IllegalArgumentException("needs 'categories'");
            List<VariantCategory> parsed = new ArrayList<>();
            for (String categoryId : categories.getKeys(false)) {
                String where2 = prefix + ", category '" + categoryId + "'";
                ConfigurationSection category = categories.getConfigurationSection(categoryId);
                if (category == null) {
                    warnings.accept(where2 + ": must be a map with name, icon and options. Category skipped.");
                    continue;
                }
                String icon = category.getString("icon", "PAPER").trim().toUpperCase(Locale.ROOT);
                if (!materialExists.test(icon)) {
                    warnings.accept(where2 + ": unknown icon material '" + icon + "'. Category skipped.");
                    continue;
                }
                ConfigurationSection options = category.getConfigurationSection("options");
                if (options == null) {
                    warnings.accept(where2 + ": needs 'options'. Category skipped.");
                    continue;
                }
                List<VariantOption> parsedOptions = new ArrayList<>();
                for (String optionId : options.getKeys(false)) {
                    String where3 = where2 + ", option '" + optionId + "'";
                    try {
                        ConfigurationSection option = options.getConfigurationSection(optionId);
                        if (option == null) throw new IllegalArgumentException("must be a map");
                        parsedOptions.add(parseOption(optionId, option, setSkills, tags, skills, where3, warnings));
                    } catch (IllegalArgumentException e) {
                        warnings.accept(where3 + ": " + e.getMessage() + ". Option skipped.");
                    }
                }
                if (parsedOptions.isEmpty()) {
                    warnings.accept(where2 + ": has no usable options. Category skipped.");
                    continue;
                }
                parsed.add(new VariantCategory(categoryId, category.getString("name", categoryId), icon,
                        category.getBoolean("show_locked", showLocked), parsedOptions));
            }
            if (parsed.isEmpty()) throw new IllegalArgumentException("has no usable categories");
            return new VariantSet(id, ids, where, parsed, tableTypes, order);
        } catch (IllegalArgumentException e) {
            warnings.accept(prefix + ": " + e.getMessage() + ". Set not loaded.");
            return null;
        }
    }

    /**
     * The set's {@code table_type}, read as recipes read theirs (one station, a list, or {@code ANY}); empty when the
     * file has none, so only stations listing it in {@code variant_sets} offer it.
     */
    static List<String> readTableTypes(ConfigurationSection yaml, String prefix, Consumer<String> warnings) {
        if (!yaml.contains("table_type")) return List.of();
        Object value = yaml.get("table_type");
        if (value instanceof ConfigurationSection) throw new IllegalArgumentException("'table_type' must be a workstation key, a list of keys, or ANY");
        List<String> types = TableTypes.parse(value, prefix, warnings);
        return types.equals(List.of(TableTypes.NONE)) ? List.of() : types;
    }

    private static VariantOption parseOption(String id, ConfigurationSection option, List<SkillRequirement> setSkills,
                                             Map<String, ? extends List<String>> tags, Function<String, SkillRequirement> skills,
                                             String context, Consumer<String> warnings) {
        List<OutputStep> steps = new ArrayList<>();
        steps.add(new FetchStep("0", FetchStep.FetchType.MARKED));
        int changes = 0;

        Object template = option.get("template");
        if (template != null) {
            String templateId;
            List<String> copy;
            if (option.isConfigurationSection("template")) {
                templateId = option.getString("template.id", "");
                copy = option.getStringList("template.copy_tags");
            } else {
                templateId = String.valueOf(template);
                copy = List.of();
            }
            if (templateId.isBlank()) throw new IllegalArgumentException("'template' needs an id (a SkysongItems saved item)");
            steps.add(new FetchStep(templateId.trim(), FetchStep.FetchType.GENERATED));
            for (String tag : copy) steps.add(new TagStep(TagStep.Operation.SET, tag.trim(), List.of("marked:0;tag:" + tag.trim())));
            changes++;
        }
        ConfigurationSection cmd = option.getConfigurationSection("cmd");
        if (cmd != null) {
            for (String kind : cmd.getKeys(false)) {
                CMDStep.CmdType type = switch (kind.toLowerCase(Locale.ROOT)) {
                    case "float", "floats" -> CMDStep.CmdType.FLOAT;
                    case "string", "strings" -> CMDStep.CmdType.STRING;
                    case "flag", "flags", "boolean", "booleans" -> CMDStep.CmdType.BOOLEAN;
                    case "color", "colors", "colour", "colours" -> CMDStep.CmdType.COLOR;
                    default -> throw new IllegalArgumentException("'cmd' kind '" + kind + "' must be float, string, flag or color");
                };
                ConfigurationSection entries = cmd.getConfigurationSection(kind);
                if (entries == null) throw new IllegalArgumentException("'cmd." + kind + "' must map indexes to values, such as { 0: \"spruce\" }");
                for (String index : entries.getKeys(false)) {
                    try {
                        if (Integer.parseInt(index.trim()) < 0) throw new NumberFormatException();
                    } catch (NumberFormatException e) {
                        throw new IllegalArgumentException("'cmd." + kind + "' index '" + index + "' must be a whole number from 0");
                    }
                    steps.add(new CMDStep(type, CMDStep.Operation.SET, index.trim(), List.of(String.valueOf(entries.get(index)))));
                }
                changes++;
            }
        }
        String model = option.getString("model");
        if (model != null) {
            if (!ModelStep.isValid(model.trim())) throw new IllegalArgumentException("'model' must be namespace:path in lowercase, got '" + model + "'");
            steps.add(new ModelStep(model.trim().equals("default") ? null : model.trim()));
            changes++;
        }
        if (option.contains("steps")) {
            List<OutputStep> extra = CompositeOutputParser.parseSteps(option.getMapList("steps"), context, warnings);
            if (extra == null) throw new IllegalArgumentException("its 'steps' can't be read");
            steps.addAll(extra);
            changes++;
        }
        if (changes == 0) throw new IllegalArgumentException("changes nothing: give it cmd, model, template or steps");

        RecipeCondition current = null;
        String currentWhen = option.getString("current_when");
        if (currentWhen != null) {
            String[] parts = VariantMenu.splitCondition(currentWhen);
            RecipeCondition.Operator operator = RecipeCondition.Operator.fromSymbol(parts[1]);
            current = new RecipeCondition("marked:0", parts[0], operator, parts[2]);
        }

        List<SkillRequirement> requirements = new ArrayList<>(setSkills);
        for (String entry : option.getStringList("skill_requirements")) requirements.add(skills.apply(entry));

        List<CostEntry> costs = new ArrayList<>();
        for (String written : option.getStringList("cost.items")) costs.add(parseCost(written, tags));
        ColorSpec color = option.isConfigurationSection("color") ? parseColor(option.getConfigurationSection("color"), tags) : null;
        return new VariantOption(id, option.getString("name", id), option.getStringList("lore"), requirements, steps, current,
                costs, option.getStringList("cost.lore"), option.getString("sound"), color);
    }

    /** An option's {@code color:} section. */
    static ColorSpec parseColor(ConfigurationSection color, Map<String, ? extends List<String>> tags) {
        Set<ColorSpec.Input> inputs = new java.util.LinkedHashSet<>();
        List<String> written = color.isList("input") ? color.getStringList("input") : List.of(color.getString("input", ""));
        for (String input : written) {
            switch (input.trim().toLowerCase(Locale.ROOT)) {
                case "hex" -> inputs.add(ColorSpec.Input.HEX);
                case "dye" -> inputs.add(ColorSpec.Input.DYE);
                default -> throw new IllegalArgumentException("'color.input' must list hex and/or dye, got '" + input + "'");
            }
        }
        if (inputs.isEmpty()) throw new IllegalArgumentException("'color.input' must list hex and/or dye");
        String def = color.getString("default", "#FFFFFF");
        int defaultColor = ColorText.parse(def);
        if (defaultColor < 0) throw new IllegalArgumentException("'color.default' must be a #RRGGBB code, got '" + def + "'");
        List<Integer> palette = new ArrayList<>();
        for (String code : color.getStringList("hex.palette")) {
            int rgb = ColorText.parse(code);
            if (rgb < 0) throw new IllegalArgumentException("'color.hex.palette' has '" + code + "', which isn't a #RRGGBB code");
            palette.add(rgb);
        }
        List<CostEntry> dyes = new ArrayList<>();
        for (String dye : color.getStringList("dye.accepts")) {
            CostEntry entry = parseCost(dye, tags);
            if (entry.amount() != 1 || entry.rule().getKind() == ConsumptionRule.Kind.KEEP) {
                throw new IllegalArgumentException("'color.dye.accepts' entry '" + dye + "' can't have *N or !keep: a dye is always used up (one item, or ^N charges)");
            }
            dyes.add(entry);
        }
        if (inputs.contains(ColorSpec.Input.DYE) && dyes.isEmpty()) throw new IllegalArgumentException("'color.input' has dye, so 'color.dye.accepts' must list the dyes");
        String mode = color.getString("dye.mode", "set").trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("set") && !mode.equals("blend")) throw new IllegalArgumentException("'color.dye.mode' must be set or blend, got '" + mode + "'");
        String current = color.getString("dye.current");
        if (mode.equals("blend") && (current == null || !current.contains(";"))) {
            throw new IllegalArgumentException("'color.dye.mode: blend' needs 'color.dye.current', a placeholder reading the item's colour such as \"pivot;cmd:color:0\"");
        }
        return new ColorSpec(inputs, defaultColor, palette, dyes, color.getString("dye.tag", "dye_color"), mode.equals("blend"), current);
    }

    /** One {@code cost.items} entry: an id or #tag, an optional {@code *N} and an optional {@code ^N} / {@code !keep}. */
    public static CostEntry parseCost(String written, Map<String, ? extends List<String>> tags) {
        String token = written.trim();
        ConsumptionRule rule = ConsumptionRule.parse(token);
        String stripped = ConsumptionRule.strip(token);
        int amount = 1;
        int star = stripped.indexOf('*');
        String id = stripped;
        if (star >= 0) {
            try {
                amount = Integer.parseInt(stripped.substring(star + 1).trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("cost '" + written + "' has a count that isn't a whole number");
            }
            if (amount < 1) throw new IllegalArgumentException("cost '" + written + "' must count at least 1");
            id = stripped.substring(0, star).trim();
        }
        if (id.isEmpty()) throw new IllegalArgumentException("cost '" + written + "' names no item");
        String suffix = token.substring(token.indexOf(id) + id.length()).replaceAll("\\*\\s*\\d+", "").trim();
        return new CostEntry(written, id + suffix, expand(id, tags, "cost '" + written + "'"), amount, rule);
    }

    private static Set<String> expand(String entry, Map<String, ? extends List<String>> tags, String what) {
        String trimmed = entry.trim();
        Set<String> ids = new LinkedHashSet<>();
        if (trimmed.startsWith("#")) {
            List<String> tagged = tags.get(trimmed.substring(1));
            if (tagged == null) throw new IllegalArgumentException(what + " names ingredient tag '" + trimmed + "', which doesn't exist");
            for (String item : tagged) ids.add(item.trim().toLowerCase(Locale.ROOT));
        } else if (!trimmed.isEmpty()) {
            ids.add(trimmed.toLowerCase(Locale.ROOT));
        }
        return ids;
    }
}
