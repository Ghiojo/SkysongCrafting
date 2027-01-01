package org.skysongdev.skysongCrafting.data.output.utils;

import org.bukkit.Color;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.skysongdev.skysongCrafting.api.AssemblyBudget;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.MissingTagException;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.recipe.assembly.Budget;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.output.steps.CMDStep;
import org.skysongdev.skysongCrafting.utils.SkysongApis;
import org.skysongdev.skysongitems.api.ItemTags;
import org.skysongdev.skysongitems.api.LoreSection;
import org.skysongdev.skysongitems.api.TagType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Resolves the values written in a composite template.
 * <p>
 * A value is either a literal ({@code "1"}, {@code "255,0,0"}, {@code "hello"}) or a placeholder.
 * Placeholders contain a {@code ;} and have the form {@code reference;data}:
 * <pre>
 *   reference:  marked:N   (the N-th marked item, counting from 0)
 *               pivot      (the item currently being edited)
 *               role:NAME:N  (the N-th item the assembly role NAME took)
 *               marked:* | role:NAME:*  every such item: the data of each, gathered into one array
 *                          (an array tag adds all its values; an item without the tag adds nothing)
 *               budget:ID  an assembly budget; data is used, capacity, left or minimum
 *   data:       tag:TAG_ID             value of a SkysongItems tag on that item; for an array
 *                                      tag every value (see {@link #resolveValues}), which a
 *                                      single-value read joins with ", "
 *               tag:TAG_ID:I           I-th value of an array tag, counting from 0
 *               tag:TAG_ID:size        number of values in an array tag
 *               cmd:float:I            I-th float of the item's custom model data
 *               cmd:string:I           I-th string
 *               cmd:boolean:I          I-th flag
 *               cmd:color:I            I-th colour, as an RGB integer
 *                                      (a missing entry reads as 0, "", false or black)
 *               cmd:floats | cmd:strings | cmd:booleans | cmd:colors   number of entries
 *               description:SECTION    one section of the item's SkysongItems description:
 *                                      physical, functional or skill ("" when it has none)
 *               material               the item's Material name (e.g. SHIELD)
 *               amount                 the stack size
 *               uuid                   a fresh random UUID (reference is ignored)
 * </pre>
 * Example: {@code marked:1;tag:dye_color} reads the dye_color tag of the second marked item.
 * <p>
 * An array tag the item doesn't have reads as an empty array (size 0), the way SkysongItems treats
 * it; any other missing tag refuses the craft.
 */
public final class PlaceholderParser {
    private PlaceholderParser() {}

    public static boolean isPlaceholder(String value) {
        return value != null && value.contains(";");
    }

    /** Separator used when a whole array tag is read where one value is expected. */
    public static final String ARRAY_JOINER = ", ";

    /**
     * What a value stands for: the values of an array tag ({@code array} true, possibly empty) or
     * exactly one value. Immutable.
     */
    public record Resolved(List<String> values, boolean array) {
        public Resolved {
            values = List.copyOf(values);
        }
    }

    /** Returns the literal unchanged, or the resolved placeholder as a string; an array tag's values are joined with ", ". */
    public static String resolve(String value, StepData stepData) throws OutputException {
        Resolved resolved = resolveValues(value, stepData);
        return resolved.array() ? String.join(ARRAY_JOINER, resolved.values()) : resolved.values().get(0);
    }

    /**
     * Like {@link #resolve}, but keeps the values of a whole array tag ({@code tag:TAG_ID} on an
     * array tag) apart instead of joining them, so a step can write each one as its own entry.
     */
    public static Resolved resolveValues(String value, StepData stepData) throws OutputException {
        if (value == null) throw new OutputException("missing value");
        value = substitute(value, stepData.getVariables());
        if (!isPlaceholder(value)) return single(value);

        String[] parts = value.split(";", 2);
        String reference = parts[0].trim();
        String data = parts[1].trim();

        String[] dataParts = data.split(":");
        String dataType = dataParts[0].trim().toLowerCase();

        if (reference.toLowerCase().startsWith("budget:")) return single(budgetValue(reference, data, stepData));
        if (MarkedSelection.isGather(reference)) return gather(reference, data, stepData);
        if (dataType.equals("uuid")) {
            return single(UUID.randomUUID().toString());
        }

        ItemStack item = resolveReference(reference, stepData);
        if (dataType.equals("material")) return single(item.getType().name());
        if (dataType.equals("amount")) return single(String.valueOf(item.getAmount()));

        ItemMeta meta = item.getItemMeta();
        if (meta == null) throw new OutputException("item referenced by '" + reference + "' has no item data");

        switch (dataType) {
            case "tag": {
                if (dataParts.length < 2) throw new OutputException("placeholder '" + value + "' needs a tag id (tag:TAG_ID)");
                String tagId = dataParts[1].trim();
                String element = dataParts.length > 2 ? dataParts[2].trim() : null;
                ItemTags tags = SkysongApis.items().tags();
                Optional<TagType> type = tags.type(tagId);
                if (type.isEmpty()) throw new OutputException("'" + tagId + "' is not a tag registered in SkysongItems");
                if (type.get().isArray()) {
                    List<String> array = arrayValues(tags, item, tagId, type.get());
                    return element == null ? new Resolved(array, true) : single(arrayElement(array, element, tagId, value));
                }
                if (element != null) {
                    throw new OutputException("'" + tagId + "' is not an array tag, so '" + value + "' can't read an entry of it (use tag:" + tagId + ")");
                }
                Optional<?> tagValue = switch (type.get()) {
                    case INT -> tags.getInt(item, tagId).stream().boxed().findFirst();
                    case FLOAT -> tags.getFloat(item, tagId);
                    case BOOL -> tags.getBool(item, tagId);
                    case STRING -> tags.getString(item, tagId);
                    default -> throw new OutputException("tag '" + tagId + "' has a type placeholders cannot read (" + type.get() + ")");
                };
                if (tagValue.isEmpty()) {
                    throw new MissingTagException("item referenced by '" + reference + "' has no '" + tagId + "' tag");
                }
                return single(String.valueOf(tagValue.get()));
            }
            case "description": {
                if (dataParts.length != 2) throw new OutputException("placeholder '" + value + "' needs a section (description:physical, description:functional or description:skill)");
                String name = dataParts[1].trim();
                Optional<LoreSection> section = DescriptionSections.parse(name);
                if (section.isEmpty()) {
                    throw new OutputException("unknown description section '" + name + "' in placeholder '" + value
                            + "' (expected " + DescriptionSections.names() + ")");
                }
                String stored = SkysongApis.items().tags().getString(item, DescriptionSections.LORE_TAG).orElse(null);
                return single(DescriptionSections.read(stored, section.get()));
            }
            case "cmd": {
                if (dataParts.length < 2) throw new OutputException("placeholder '" + value + "' needs a custom model data kind (cmd:float:I, cmd:color:I, ...)");
                CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
                String kind = dataParts[1].trim().toLowerCase();
                switch (kind) {
                    case "floats": return single(String.valueOf(cmd.getFloats().size()));
                    case "strings": return single(String.valueOf(cmd.getStrings().size()));
                    case "booleans": case "flags": return single(String.valueOf(cmd.getFlags().size()));
                    case "colors": return single(String.valueOf(cmd.getColors().size()));
                }
                if (dataParts.length < 3) throw new OutputException("placeholder '" + value + "' needs an index (cmd:" + kind + ":I)");
                int index = parseInt(dataParts[2].trim(), "index in placeholder '" + value + "'");
                switch (kind) {
                    case "float": return single(String.valueOf(indexed(cmd.getFloats(), index, CMDStep.padValue(CMDStep.CmdType.FLOAT, Float.class), value)));
                    case "string": return single(indexed(cmd.getStrings(), index, CMDStep.padValue(CMDStep.CmdType.STRING, String.class), value));
                    case "boolean": case "flag": return single(String.valueOf(indexed(cmd.getFlags(), index, CMDStep.padValue(CMDStep.CmdType.BOOLEAN, Boolean.class), value)));
                    case "color": return single(String.valueOf(indexed(cmd.getColors(), index, CMDStep.padValue(CMDStep.CmdType.COLOR, Color.class), value).asRGB()));
                    default: throw new OutputException("unknown custom model data kind '" + kind + "' in placeholder '" + value + "'");
                }
            }
            default:
                throw new OutputException("unknown data type '" + dataType + "' in placeholder '" + value + "' (expected tag, cmd, description, material, amount or uuid)");
        }
    }

    /** Replaces each {@code {name}} of a known variable with its value; other braces are left alone. */
    public static String substitute(String value, java.util.Map<String, String> variables) {
        if (variables.isEmpty() || value.indexOf('{') < 0) return value;
        String result = value;
        for (java.util.Map.Entry<String, String> variable : variables.entrySet()) {
            result = result.replace("{" + variable.getKey() + "}", variable.getValue());
        }
        return result;
    }

    /** Resolves {@code marked:N} or {@code pivot} to an item. */
    public static ItemStack resolveReference(String reference, StepData stepData) throws OutputException {
        String[] refParts = reference.split(":");
        String refType = refParts[0].trim().toLowerCase();
        switch (refType) {
            case "pivot": {
                ItemStack pivot = stepData.getPivotItem();
                if (pivot == null) throw new OutputException("'pivot' used before any 'fetch' step");
                return pivot;
            }
            case "marked": {
                if (refParts.length < 2) throw new OutputException("'marked' reference needs an index (marked:N)");
                int index = parseInt(refParts[1].trim(), "marked index '" + reference + "'");
                int count = stepData.getMarkedItems().size();
                if (index < 0 || index >= count) {
                    throw new OutputException("marked item " + index + " does not exist (this recipe marked " + count + " item" + (count == 1 ? "" : "s") + ")");
                }
                return stepData.getMarkedItems().get(index).getItemStack();
            }
            case "role": {
                int index = MarkedSelection.select(reference, roles(stepData)).get(0);
                return stepData.getMarkedItems().get(index).getItemStack();
            }
            default:
                throw new OutputException("unknown reference '" + reference + "' (expected marked:N, role:NAME:N, pivot or budget:ID)");
        }
    }

    /**
     * {@code marked:*;DATA} or {@code role:NAME:*;DATA}: DATA read from each of those items, in marked order,
     * as one array. An array tag adds all its values; an item without a single-value tag adds nothing.
     */
    private static Resolved gather(String reference, String data, StepData stepData) throws OutputException {
        List<String> values = new ArrayList<>();
        for (int index : MarkedSelection.select(reference, roles(stepData))) {
            try {
                values.addAll(resolveValues("marked:" + index + ";" + data, stepData).values());
            } catch (MissingTagException e) {
                // gathering: an item without the tag contributes nothing
            }
        }
        return new Resolved(values, true);
    }

    private static List<String> roles(StepData stepData) {
        List<String> roles = new ArrayList<>();
        for (MarkedItem marked : stepData.getMarkedItems()) roles.add(marked.getRole());
        return roles;
    }

    /** {@code budget:ID;used | capacity | left | minimum}: the assembly craft's budget, as checked before the craft. */
    private static String budgetValue(String reference, String data, StepData stepData) throws OutputException {
        String id = reference.substring(reference.indexOf(':') + 1).trim();
        AssemblyBudget budget = stepData.getBudgets().get(id);
        if (budget == null) {
            throw new OutputException(stepData.getBudgets().isEmpty()
                    ? "'" + reference + "' needs an assembly recipe with budgets"
                    : "this recipe has no budget '" + id + "' (it has " + stepData.getBudgets().keySet() + ")");
        }
        double value = switch (data.toLowerCase()) {
            case "used" -> budget.used();
            case "capacity" -> budget.capacity();
            case "left" -> budget.capacity() - budget.used();
            case "minimum" -> budget.minimum();
            default -> throw new OutputException("'" + reference + ";" + data + "' must read used, capacity, left or minimum");
        };
        return Budget.number(value);
    }

    // ---- typed helpers used by the steps ----

    public static int resolveInt(String value, StepData stepData, String what) throws OutputException {
        String resolved = resolve(value, stepData);
        try {
            return Math.round(Float.parseFloat(resolved));
        } catch (NumberFormatException e) {
            throw new OutputException(what + " must be a number, got '" + resolved + "'" + (isPlaceholder(value) ? " (from " + value + ")" : ""));
        }
    }

    public static float resolveFloat(String value, StepData stepData, String what) throws OutputException {
        return toFloat(resolve(value, stepData), value, what);
    }

    public static boolean resolveBoolean(String value, StepData stepData, String what) throws OutputException {
        return toBoolean(resolve(value, stepData), value, what);
    }

    /** Accepts {@code R,G,B}, {@code #RRGGBB}, or an RGB integer (which is what colour tags store). */
    public static Color resolveColor(String value, StepData stepData, String what) throws OutputException {
        return toColor(resolve(value, stepData), value, what);
    }

    // ---- conversions of an already resolved value; source is what the file wrote, for messages ----

    public static float toFloat(String resolved, String source, String what) throws OutputException {
        try {
            return Float.parseFloat(resolved);
        } catch (NumberFormatException e) {
            throw new OutputException(what + " must be a number, got '" + resolved + "'" + from(source));
        }
    }

    public static boolean toBoolean(String resolved, String source, String what) throws OutputException {
        String text = resolved.trim().toLowerCase();
        if (text.equals("true")) return true;
        if (text.equals("false")) return false;
        throw new OutputException(what + " must be true or false, got '" + text + "'" + from(source));
    }

    /** Accepts {@code R,G,B}, {@code #RRGGBB}, or an RGB integer (which is what colour tags store). */
    public static Color toColor(String resolved, String source, String what) throws OutputException {
        String text = resolved.trim();
        try {
            if (text.contains(",")) {
                String[] rgb = text.split(",");
                if (rgb.length != 3) throw new NumberFormatException();
                return Color.fromRGB(Integer.parseInt(rgb[0].trim()), Integer.parseInt(rgb[1].trim()), Integer.parseInt(rgb[2].trim()));
            }
            if (text.startsWith("#")) {
                return Color.fromRGB(Integer.parseInt(text.substring(1), 16));
            }
            return Color.fromRGB(Integer.parseInt(text));
        } catch (IllegalArgumentException e) {
            throw new OutputException(what + " must be a colour (R,G,B / #RRGGBB / RGB integer), got '" + text + "'" + from(source));
        }
    }

    private static String from(String source) {
        return isPlaceholder(source) ? " (from " + source + ")" : "";
    }

    private static Resolved single(String value) {
        return new Resolved(List.of(value), false);
    }

    /** Every value of an array tag on the item, as text; a missing tag is an empty array. */
    private static List<String> arrayValues(ItemTags tags, ItemStack item, String tagId, TagType type) throws OutputException {
        Optional<List<?>> values = switch (type) {
            case INT_ARRAY -> tags.getIntArray(item, tagId).map(l -> l);
            case FLOAT_ARRAY -> tags.getFloatArray(item, tagId).map(l -> l);
            case BOOL_ARRAY -> tags.getBoolArray(item, tagId).map(l -> l);
            case STRING_ARRAY -> tags.getStringArray(item, tagId).map(l -> l);
            default -> throw new OutputException("tag '" + tagId + "' has an array type placeholders cannot read (" + type + ")");
        };
        List<String> text = new ArrayList<>();
        for (Object v : values.orElse(List.of())) text.add(String.valueOf(v));
        return text;
    }

    /**
     * The {@code I} or {@code size} part of {@code tag:TAG_ID:I} / {@code tag:TAG_ID:size} on an array.
     * An index past the end refuses the craft, as a missing tag does.
     */
    static String arrayElement(List<String> array, String element, String tagId, String placeholder) throws OutputException {
        if (element.equalsIgnoreCase("size")) return String.valueOf(array.size());
        int index = parseInt(element, "index in placeholder '" + placeholder + "'");
        if (index < 0) {
            throw new OutputException("index " + index + " is negative in '" + placeholder + "' (indexes start at 0)");
        }
        if (index >= array.size()) {
            throw new OutputException("array tag '" + tagId + "' has no entry " + index + " (it holds " + array.size() + ")");
        }
        return array.get(index);
    }

    private static int parseInt(String s, String what) throws OutputException {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new OutputException(what + " must be a whole number, got '" + s + "'");
        }
    }

    /**
     * The entry at {@code index}, or {@code missing} (the cmd step's padding value) when the item has
     * no such entry, so a missing number reads as 0, the way the cmd step would pad it.
     */
    static <T> T indexed(List<T> list, int index, T missing, String placeholder) throws OutputException {
        if (index < 0) {
            throw new OutputException("index " + index + " is negative in '" + placeholder + "' (indexes start at 0)");
        }
        return index < list.size() ? list.get(index) : missing;
    }
}
