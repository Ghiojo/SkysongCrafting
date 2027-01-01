package org.skysongdev.skysongCrafting.utils;

import org.bukkit.configuration.file.YamlConfiguration;
import org.skysongdev.skysongCrafting.SkysongCrafting;
import org.skysongdev.skysongCrafting.data.item.TemplateItem;
import org.skysongdev.skysongCrafting.data.output.CompositeOutput;
import org.skysongdev.skysongCrafting.data.output.steps.*;
import org.skysongdev.skysongCrafting.data.output.utils.DescriptionSections;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Reads the {@code steps} list of a composite output file into {@link OutputStep}s.
 * See docs/COMPOSITE_FORMAT.md.
 * <p>
 * Any mistake in any step refuses the whole output (returns {@code null}) after logging a warning
 * that names the file and the step number, so a half-loaded template can never run on a server.
 */
public final class CompositeOutputParser {
    private CompositeOutputParser() {}

    /**
     * The shape of a time SkysongItems reads: numbers each followed by a unit, such as {@code 24h}
     * or {@code 1d12h}. Units are letters, since plugins may register their own; SkysongItems
     * checks the unit itself when the step runs.
     */
    private static final Pattern DURATION = Pattern.compile("(\\d+[a-zA-Z]+)+");

    /** Thrown internally for a malformed step; the message is logged with the step number. */
    private static class ParseException extends Exception {
        ParseException(String message) { super(message); }
    }

    public static CompositeOutput parse(File file, YamlConfiguration yaml,
                                        ArrayList<TemplateItem> outputItems, ArrayList<String> outputStrings) {
        return parse(file, yaml, outputItems, outputStrings, message -> SkysongCrafting.Instance().getLogger().warning(message));
    }

    /** Same as {@link #parse(File, YamlConfiguration, ArrayList, ArrayList)} with an explicit warning sink (used by tests). */
    public static CompositeOutput parse(File file, YamlConfiguration yaml,
                                        ArrayList<TemplateItem> outputItems, ArrayList<String> outputStrings,
                                        Consumer<String> warnings) {
        List<Map<?, ?>> rawSteps = yaml.getMapList("steps");
        if (rawSteps.isEmpty()) {
            warn(warnings, file, "has no 'steps' list" + (yaml.contains("output_steps") ? " (found the old 'output_steps' map; see docs/COMPOSITE_FORMAT.md)" : ""));
            return null;
        }

        List<OutputStep> steps = new ArrayList<>();
        boolean hasSave = false;
        for (int i = 0; i < rawSteps.size(); i++) {
            Map<?, ?> raw = rawSteps.get(i);
            try {
                OutputStep step = parseStep(raw);
                if (step instanceof SaveStep) hasSave = true;
                steps.add(step);
            } catch (ParseException e) {
                warn(warnings, file, "step " + (i + 1) + ": " + e.getMessage() + ". Output not loaded.");
                return null;
            }
        }
        if (!hasSave) {
            warn(warnings, file, "has no 'save' step, so it would never produce an item. Output not loaded.");
            return null;
        }
        return new CompositeOutput(outputItems, outputStrings, steps);
    }

    /**
     * Reads a list of steps that isn't a whole output file, such as a variant option's {@code steps}: no
     * {@code save} is needed, since the caller takes the pivot.
     *
     * @param context names the file and entry in warnings
     * @return the steps, or {@code null} after a warning naming the step
     */
    public static List<OutputStep> parseSteps(List<Map<?, ?>> rawSteps, String context, Consumer<String> warnings) {
        List<OutputStep> steps = new ArrayList<>();
        for (int i = 0; i < rawSteps.size(); i++) {
            try {
                steps.add(parseStep(rawSteps.get(i)));
            } catch (ParseException e) {
                warnings.accept(context + ", step " + (i + 1) + ": " + e.getMessage() + ".");
                return null;
            }
        }
        return steps;
    }

    private static OutputStep parseStep(Map<?, ?> raw) throws ParseException {
        String type = requireString(raw, "type").toLowerCase();
        switch (type) {
            case "model": {
                String model = requireString(raw, "item_model").trim();
                if (!ModelStep.isValid(model)) {
                    throw new ParseException("'item_model' must be namespace:path in lowercase, or default, got '" + model + "'");
                }
                return new ModelStep(model.equals("default") ? null : model);
            }
            case "constituents": {
                Constituents.From from = raw.get("from") == null ? Constituents.From.CONSUMED : requireEnum(raw, "from", Constituents.From.class);
                Constituents.Nested nested = raw.get("nested") == null ? Constituents.Nested.FLATTEN : requireEnum(raw, "nested", Constituents.Nested.class);
                ConstituentsStep.Operation op = raw.get("operation") == null ? ConstituentsStep.Operation.SET : requireEnum(raw, "operation", ConstituentsStep.Operation.class);
                return new ConstituentsStep(from, nested, op, new java.util.LinkedHashSet<>(stringList(raw, "roles")));
            }
            case "fetch": {
                FetchStep.FetchType fetchType = requireEnum(raw, "fetch_type", FetchStep.FetchType.class);
                String fetchId = requireString(raw, "fetch_id");
                if (fetchType == FetchStep.FetchType.MARKED) {
                    try {
                        Integer.parseInt(fetchId);
                    } catch (NumberFormatException e) {
                        throw new ParseException("'fetch_id' must be a marked index (0, 1, ...) when fetch_type is marked, got '" + fetchId + "'");
                    }
                }
                return new FetchStep(fetchId, fetchType);
            }
            case "tag": {
                TagStep.Operation op = requireEnum(raw, "operation", TagStep.Operation.class);
                String tagId = requireString(raw, "tag_id");
                List<String> values = stringList(raw, "values");
                if (op != TagStep.Operation.REMOVE && values.isEmpty()) {
                    throw new ParseException("'" + op.name().toLowerCase() + "' needs a 'values' list");
                }
                StepTiming timing = readTiming(raw);
                if (op == TagStep.Operation.REMOVE && timing.kind() == StepTiming.Kind.FOR) {
                    throw new ParseException("'remove' on a tag can't take a 'duration' (use after or every)");
                }
                return new TagStep(op, tagId, values, timing);
            }
            case "trait":
            case "property": { // 'property' / 'property_id': the names from before SkysongItems renamed properties to traits
                TraitStep.Operation op = requireEnum(raw, "operation", TraitStep.Operation.class);
                String traitId = optionalString(raw, "trait_id");
                if (traitId == null) traitId = optionalString(raw, "property_id");
                if (traitId == null) throw new ParseException("missing 'trait_id'");
                StepTiming timing = readTiming(raw);
                Map<String, List<String>> valueTags = readValueTags(raw);
                if (!valueTags.isEmpty() && !TraitStep.allowsValueTags(op, timing)) {
                    throw new ParseException("'value_tags' only goes with 'set', now or for a 'duration'");
                }
                return new TraitStep(op, traitId, timing, valueTags);
            }
            case "description": {
                String name = requireString(raw, "section");
                org.skysongdev.skysongitems.api.LoreSection section = DescriptionSections.parse(name)
                        .orElseThrow(() -> new ParseException("'section' must be " + DescriptionSections.names() + ", got '" + name + "'"));
                List<String> values = stringList(raw, "values");
                if (values.isEmpty()) throw new ParseException("'description' needs a 'values' list with the new text");
                return new DescriptionStep(section, values);
            }
            case "lore": {
                LoreStep.Operation op = requireEnum(raw, "operation", LoreStep.Operation.class);
                List<String> lines = stringList(raw, "lines");
                if (op == LoreStep.Operation.SET) {
                    if (lines.isEmpty()) throw new ParseException("'set' needs a 'lines' list");
                    if (lines.size() > LoreStep.MAX_LINES) {
                        throw new ParseException("'lines' has " + lines.size() + " lines; SkysongItems allows at most " + LoreStep.MAX_LINES);
                    }
                }
                LoreStep.Position position = raw.get("position") == null
                        ? LoreStep.Position.AFTER_TRAITS : requireEnum(raw, "position", LoreStep.Position.class);
                return new LoreStep(op, lines, position, readBoolean(raw, "joined"));
            }
            case "charges":
            case "hp": {
                MeterStep.Meter meter = type.equals("hp") ? MeterStep.Meter.HP : MeterStep.Meter.CHARGES;
                MeterStep.Operation op = requireEnum(raw, "operation", MeterStep.Operation.class);
                List<String> values = stringList(raw, "values");
                if (op != MeterStep.Operation.REMOVE && values.isEmpty()) {
                    throw new ParseException("'" + op.name().toLowerCase() + "' needs a 'values' list");
                }
                StepTiming timing = readTiming(raw);
                if (!MeterStep.allows(op, timing.kind())) {
                    throw new ParseException(MeterStep.describeAllowed(op));
                }
                return new MeterStep(meter, op, values, timing);
            }
            case "transform": {
                StepTiming timing = readTiming(raw);
                if (!timing.isScheduled()) {
                    throw new ParseException("'transform' needs 'after' or 'every'");
                }
                return new TransformStep(timing);
            }
            case "timers": {
                requireEnum(raw, "operation", TimersStep.Operation.class);
                return new TimersStep(optionalString(raw, "action"), optionalString(raw, "target"));
            }
            case "cmd": {
                CMDStep.CmdType cmdType = requireEnum(raw, "cmd_type", CMDStep.CmdType.class);
                CMDStep.Operation op = requireEnum(raw, "operation", CMDStep.Operation.class);
                String index = optionalString(raw, "index");
                List<String> values = stringList(raw, "values");
                if (op != CMDStep.Operation.ADD && index == null) {
                    throw new ParseException("'" + op.name().toLowerCase() + "' needs an 'index'");
                }
                if (op != CMDStep.Operation.REMOVE && values.isEmpty()) {
                    throw new ParseException("'" + op.name().toLowerCase() + "' needs a 'values' list");
                }
                return new CMDStep(cmdType, op, index, values);
            }
            case "blend": {
                String tagId = requireString(raw, "tag_id");
                List<String> sources = stringList(raw, "sources");
                if (sources.size() < 2) {
                    throw new ParseException("'blend' needs a 'sources' list with at least two item references");
                }
                return new BlendStep(tagId, sources);
            }
            case "save": {
                int amount = 1;
                Object rawAmount = raw.get("amount");
                if (rawAmount != null) {
                    try {
                        amount = Integer.parseInt(String.valueOf(rawAmount));
                    } catch (NumberFormatException e) {
                        throw new ParseException("'amount' must be a whole number, got '" + rawAmount + "'");
                    }
                    if (amount < 1) throw new ParseException("'amount' must be at least 1");
                }
                return new SaveStep(amount);
            }
            default:
                throw new ParseException("unknown step type '" + type + "' (expected fetch, tag, constituents, model, trait, lore, description, charges, hp, transform, timers, cmd, blend or save)");
        }
    }

    /**
     * Reads a step's optional {@code duration}, {@code after} or {@code every}; at most one may be given.
     */
    private static StepTiming readTiming(Map<?, ?> raw) throws ParseException {
        StepTiming timing = StepTiming.NOW;
        for (StepTiming.Kind kind : new StepTiming.Kind[]{StepTiming.Kind.FOR, StepTiming.Kind.AFTER, StepTiming.Kind.EVERY}) {
            String time = optionalString(raw, kind.key());
            if (time == null) continue;
            if (timing.kind() != StepTiming.Kind.NOW) {
                throw new ParseException("use only one of 'duration', 'after' and 'every'");
            }
            if (!DURATION.matcher(time).matches()) {
                throw new ParseException("'" + kind.key() + "' must be a time such as 30m, 24h, 7d or 1d12h, got '" + time + "'");
            }
            timing = new StepTiming(kind, time);
        }
        return timing;
    }

    /**
     * Reads a trait step's optional {@code value_tags}: a map of tag id to one value or a list of
     * values, in file order.
     */
    private static Map<String, List<String>> readValueTags(Map<?, ?> raw) throws ParseException {
        Object value = raw.get("value_tags");
        Map<String, List<String>> valueTags = new LinkedHashMap<>();
        if (value == null) return valueTags;
        if (!(value instanceof Map<?, ?> map)) {
            throw new ParseException("'value_tags' must be a map of tag id to value, such as 'maker: \"pivot;uuid\"'");
        }
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            String tagId = entry.getKey() == null ? "" : String.valueOf(entry.getKey()).trim();
            List<String> values = toStringList(entry.getValue());
            if (tagId.isEmpty() || values.isEmpty()) {
                throw new ParseException("'value_tags' entry '" + tagId + "' needs a tag id and a value");
            }
            valueTags.put(tagId, values);
        }
        return valueTags;
    }

    // ---- field helpers ----

    /** An optional {@code true} / {@code false}; false when missing. */
    private static boolean readBoolean(Map<?, ?> raw, String key) throws ParseException {
        String value = optionalString(raw, key);
        if (value == null) return false;
        return switch (value.toLowerCase(Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            default -> throw new ParseException("'" + key + "' must be true or false, got '" + value + "'");
        };
    }

    private static String requireString(Map<?, ?> raw, String key) throws ParseException {
        String value = optionalString(raw, key);
        if (value == null) throw new ParseException("missing '" + key + "'");
        return value;
    }

    private static String optionalString(Map<?, ?> raw, String key) {
        Object value = raw.get(key);
        if (value == null) return null;
        String s = String.valueOf(value).trim();
        return s.isEmpty() ? null : s;
    }

    private static <E extends Enum<E>> E requireEnum(Map<?, ?> raw, String key, Class<E> type) throws ParseException {
        String value = requireString(raw, key);
        try {
            return Enum.valueOf(type, value.toUpperCase());
        } catch (IllegalArgumentException e) {
            StringBuilder options = new StringBuilder();
            for (E constant : type.getEnumConstants()) {
                if (options.length() > 0) options.append(", ");
                options.append(constant.name().toLowerCase());
            }
            throw new ParseException("'" + key + "' is '" + value + "', expected one of: " + options);
        }
    }

    /** Accepts a YAML list or a single scalar, so {@code values: "1"} and {@code values: ["1"]} both work. */
    private static List<String> stringList(Map<?, ?> raw, String key) {
        return toStringList(raw.get(key));
    }

    private static List<String> toStringList(Object value) {
        List<String> result = new ArrayList<>();
        if (value == null) return result;
        if (value instanceof List<?> list) {
            for (Object o : list) if (o != null) result.add(String.valueOf(o));
        } else {
            result.add(String.valueOf(value));
        }
        return result;
    }

    private static void warn(Consumer<String> warnings, File file, String message) {
        warnings.accept("Composite output '" + file.getName() + "' " + message);
    }
}
