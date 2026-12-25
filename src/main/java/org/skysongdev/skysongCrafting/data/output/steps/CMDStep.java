package org.skysongdev.skysongCrafting.data.output.steps;

import org.bukkit.Color;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits one of the four custom model data lists of the pivot item.
 * <pre>
 *   - type: cmd
 *     cmd_type: float | string | boolean | color
 *     operation: set | add | remove
 *     index: 2                                  # set/remove: required. add: optional (append when absent)
 *     values: ["marked:1;tag:dye_color"]        # set/add only; floats sum all values, others take the first
 * </pre>
 * When a value is a whole SkysongItems array tag ({@code "marked:0;tag:effects"} on a
 * {@code string_array} tag, for example), the values are not summed or cut to the first: every
 * value of every entry, each array spread out in order, is written as its own consecutive entry.
 * {@code set} overwrites from {@code index} on, {@code add} inserts them at {@code index} (or
 * appends them). An empty array writes nothing. Single entries of an array are read with
 * {@code tag:TAG_ID:I}, their count with {@code tag:TAG_ID:size}.
 * {@code index} and every value may be a placeholder, e.g. {@code index: "marked:0;tag:layer_count"}.
 * Colours accept {@code R,G,B}, {@code #RRGGBB} or an RGB integer (what colour tags store).
 * <p>
 * Indexes start at 0. An item without custom model data, or with a list shorter than the index,
 * is not an error: the list is created and padded up to the index with {@link #padValue} entries
 * ({@code 0} for floats, {@code ""} for strings, {@code false} for booleans, black for colours),
 * the same fillers SkysongItems' {@code /si cmd set} uses. Removing an entry that isn't there
 * leaves the list as it is.
 */
public class CMDStep extends OutputStep {
    public enum CmdType { FLOAT, STRING, BOOLEAN, COLOR }
    public enum Operation { SET, ADD, REMOVE }

    private final CmdType cmdType;
    private final Operation operation;
    private final String index;      // null = none given
    private final List<String> values;

    public CMDStep(CmdType cmdType, Operation operation, String index, List<String> values) {
        this.cmdType = cmdType;
        this.operation = operation;
        this.index = index;
        this.values = values;
    }

    @Override
    public String getType() {
        return "cmd";
    }

    @Override
    public StepData execute(StepData stepData) throws OutputException {
        ItemStack item = requirePivot(stepData);
        ItemMeta meta = item.getItemMeta();
        // Paper hands back an empty component when the item has none, so a missing CMD is an empty list.
        CustomModelDataComponent cmd = meta.getCustomModelDataComponent();
        Integer i = index == null ? null : PlaceholderParser.resolveInt(index, stepData, "index");

        switch (cmdType) {
            case FLOAT: {
                List<Float> list = new ArrayList<>(cmd.getFloats());
                editAll(list, operation, i, padValue(cmdType, Float.class),
                        () -> entries(stepData, (v, src) -> PlaceholderParser.toFloat(v, src, "float value"), true));
                cmd.setFloats(list);
                break;
            }
            case STRING: {
                List<String> list = new ArrayList<>(cmd.getStrings());
                editAll(list, operation, i, padValue(cmdType, String.class),
                        () -> entries(stepData, (v, src) -> v, false));
                cmd.setStrings(list);
                break;
            }
            case BOOLEAN: {
                List<Boolean> list = new ArrayList<>(cmd.getFlags());
                editAll(list, operation, i, padValue(cmdType, Boolean.class),
                        () -> entries(stepData, (v, src) -> PlaceholderParser.toBoolean(v, src, "boolean value"), false));
                cmd.setFlags(list);
                break;
            }
            case COLOR: {
                List<Color> list = new ArrayList<>(cmd.getColors());
                editAll(list, operation, i, padValue(cmdType, Color.class),
                        () -> entries(stepData, (v, src) -> PlaceholderParser.toColor(v, src, "color value"), false));
                cmd.setColors(list);
                break;
            }
        }

        meta.setCustomModelDataComponent(cmd);
        item.setItemMeta(meta);
        stepData.setPivotItem(item);
        return stepData;
    }

    /** Produces the value a {@code set} or {@code add} writes; only called when one is needed. */
    public interface ValueSupplier<T> {
        T get() throws OutputException;
    }

    /** Turns one resolved value into a list entry; {@code source} is the value as the file wrote it. */
    public interface Converter<T> {
        T convert(String resolved, String source) throws OutputException;
    }

    /** One configured value after its placeholder was read: the text the file wrote and what it stands for. */
    record Entry(String source, PlaceholderParser.Resolved resolved) {}

    /** Reads every configured value once, then works out what to write. */
    private <T> List<T> entries(StepData stepData, Converter<T> converter, boolean sumNumbers) throws OutputException {
        List<Entry> entries = new ArrayList<>();
        for (String v : requireValues()) entries.add(new Entry(v, PlaceholderParser.resolveValues(v, stepData)));
        return combine(entries, converter, sumNumbers);
    }

    /**
     * What a {@code set} or {@code add} writes, in order. With an array among the entries, every
     * value of every entry (arrays spread out) is its own entry. Otherwise one value: the sum of all
     * entries for floats ({@code sumNumbers}), the first entry for the other kinds.
     */
    static <T> List<T> combine(List<Entry> entries, Converter<T> converter, boolean sumNumbers) throws OutputException {
        boolean spread = false;
        for (Entry e : entries) spread |= e.resolved().array();
        if (spread) {
            List<T> out = new ArrayList<>();
            for (Entry e : entries) {
                for (String v : e.resolved().values()) out.add(converter.convert(v, e.source()));
            }
            return out;
        }
        if (sumNumbers) {
            float sum = 0;
            for (Entry e : entries) sum += PlaceholderParser.toFloat(e.resolved().values().get(0), e.source(), "float value");
            return List.of(converter.convert(String.valueOf(sum), String.valueOf(sum)));
        }
        Entry first = entries.get(0);
        return List.of(converter.convert(first.resolved().values().get(0), first.source()));
    }

    /**
     * The filler a missing entry of {@code type}'s list gets when the list is padded up to an index:
     * {@code 0f}, {@code ""}, {@code false} or black, as SkysongItems' {@code /si cmd set} pads.
     * Placeholders such as {@code cmd:float:3} read a missing entry as this value too.
     */
    public static <T> T padValue(CmdType type, Class<T> valueClass) {
        Object value = switch (type) {
            case FLOAT -> 0f;
            case STRING -> "";
            case BOOLEAN -> false;
            case COLOR -> Color.fromRGB(0, 0, 0);
        };
        return valueClass.cast(value);
    }

    /**
     * Applies {@code operation} to {@code list} in place with a single value. {@code index} is
     * 0-based, or null when the step gave none. A list shorter than the index (an empty one, for an
     * item without custom model data) is first padded with {@code filler}, so {@code set} and
     * {@code add} always land on {@code index}; {@code remove} of an entry that isn't there changes nothing.
     */
    static <T> void edit(List<T> list, Operation operation, Integer index, T filler, ValueSupplier<T> value) throws OutputException {
        editAll(list, operation, index, filler, () -> List.of(value.get()));
    }

    /**
     * Like {@link #edit}, with any number of values written as consecutive entries: {@code set}
     * overwrites {@code index}, {@code index + 1}, ... (padding first, growing the list as needed),
     * {@code add} inserts them in order at {@code index}, or appends them. No values changes nothing.
     */
    static <T> void editAll(List<T> list, Operation operation, Integer index, T filler, ValueSupplier<List<T>> values) throws OutputException {
        if (index == null) {
            if (operation != Operation.ADD) {
                throw new OutputException("'" + operation.name().toLowerCase() + "' needs an 'index'");
            }
            list.addAll(values.get());
            return;
        }
        if (index < 0) {
            throw new OutputException("index " + index + " is negative (indexes start at 0)");
        }
        switch (operation) {
            case SET: {
                List<T> vs = values.get();
                if (vs.isEmpty()) break;
                pad(list, index + vs.size(), filler);
                for (int k = 0; k < vs.size(); k++) list.set(index + k, vs.get(k));
                break;
            }
            case ADD: {
                List<T> vs = values.get();
                if (vs.isEmpty()) break;
                pad(list, index, filler);
                list.addAll(index, vs);
                break;
            }
            case REMOVE: {
                if (index < list.size()) list.remove((int) index);
                break;
            }
        }
    }

    private static <T> void pad(List<T> list, int size, T filler) {
        while (list.size() < size) list.add(filler);
    }

    private List<String> requireValues() throws OutputException {
        if (values == null || values.isEmpty()) {
            throw new OutputException("'" + operation.name().toLowerCase() + "' needs at least one entry in 'values'");
        }
        return values;
    }
}
