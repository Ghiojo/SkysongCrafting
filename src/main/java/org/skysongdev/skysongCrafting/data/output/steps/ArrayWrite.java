package org.skysongdev.skysongCrafting.data.output.steps;

import org.skysongdev.skysongCrafting.data.output.OutputException;

import java.util.ArrayList;
import java.util.List;

/** How the tag step combines values for an array tag (pure, so it can be tested). */
public final class ArrayWrite {
    /** SkysongItems' limit on the values of one array tag. */
    public static final int MAX_VALUES = 64;

    private ArrayWrite() {}

    /**
     * @param current  the values the item has now (for {@code add}); empty for {@code set}
     * @param added    the values the step writes, in order
     * @param distinct whether the tag keeps each value once: repeats are then dropped, keeping the first
     * @return the whole array to store
     * @throws OutputException when it would hold more than {@link #MAX_VALUES} values
     */
    public static <T> List<T> combine(List<T> current, List<T> added, boolean distinct, String tagId) throws OutputException {
        List<T> result = new ArrayList<>(current);
        for (T value : added) {
            if (distinct && result.contains(value)) continue;
            result.add(value);
        }
        if (result.size() > MAX_VALUES) {
            throw new OutputException("array tag '" + tagId + "' would hold " + result.size() + " values; array tags hold at most " + MAX_VALUES);
        }
        return result;
    }

    /** The values left after {@code remove} takes each of {@code removed} out (every copy of it). */
    public static <T> List<T> without(List<T> current, List<T> removed) {
        List<T> result = new ArrayList<>(current);
        result.removeAll(removed);
        return result;
    }
}
