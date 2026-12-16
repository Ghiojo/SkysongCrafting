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
                edit(list, operation, i, padValue(cmdType, Float.class), () -> {
                    float sum = 0;
                    for (String v : requireValues()) sum += PlaceholderParser.resolveFloat(v, stepData, "float value");
                    return sum;
                });
                cmd.setFloats(list);
                break;
            }
            case STRING: {
                List<String> list = new ArrayList<>(cmd.getStrings());
                edit(list, operation, i, padValue(cmdType, String.class),
                        () -> PlaceholderParser.resolve(requireValues().get(0), stepData));
                cmd.setStrings(list);
                break;
            }
            case BOOLEAN: {
                List<Boolean> list = new ArrayList<>(cmd.getFlags());
                edit(list, operation, i, padValue(cmdType, Boolean.class),
                        () -> PlaceholderParser.resolveBoolean(requireValues().get(0), stepData, "boolean value"));
                cmd.setFlags(list);
                break;
            }
            case COLOR: {
                List<Color> list = new ArrayList<>(cmd.getColors());
                edit(list, operation, i, padValue(cmdType, Color.class),
                        () -> PlaceholderParser.resolveColor(requireValues().get(0), stepData, "color value"));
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
     * Applies {@code operation} to {@code list} in place. {@code index} is 0-based, or null when the
     * step gave none. A list shorter than the index (an empty one, for an item without custom model
     * data) is first padded with {@code filler}, so {@code set} and {@code add} always land on
     * {@code index}; {@code remove} of an entry that isn't there changes nothing.
     */
    static <T> void edit(List<T> list, Operation operation, Integer index, T filler, ValueSupplier<T> value) throws OutputException {
        if (index == null) {
            if (operation != Operation.ADD) {
                throw new OutputException("'" + operation.name().toLowerCase() + "' needs an 'index'");
            }
            list.add(value.get());
            return;
        }
        if (index < 0) {
            throw new OutputException("index " + index + " is negative (indexes start at 0)");
        }
        switch (operation) {
            case SET: {
                T v = value.get();
                pad(list, index + 1, filler);
                list.set(index, v);
                break;
            }
            case ADD: {
                T v = value.get();
                pad(list, index, filler);
                list.add(index, v);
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
