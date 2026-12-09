package org.skysongdev.skysongCrafting.data.yield;

import org.skysongdev.skysongCrafting.data.output.OutputType;

import java.util.Locale;
import java.util.function.Consumer;

/** A recipe's {@code yield:} key: whether yield modifiers may change its amounts. */
public final class YieldMode {
    private YieldMode() {
    }

    /**
     * Open for basic and random outputs. Locked for random_id (a stack of copies would share one id) and
     * composite (it edits an ingredient, so more of it would copy that ingredient).
     */
    public static boolean lockedByDefault(OutputType type) {
        return type == OutputType.RANDOM_ID || type == OutputType.COMPOSITE;
    }

    /**
     * @param value    the recipe's {@code yield} value, or null when absent
     * @param type     the recipe's output type, for the default
     * @param fileName the recipe file, for warnings
     * @return true when the yield is locked
     */
    public static boolean parseLocked(Object value, OutputType type, String fileName, Consumer<String> warn) {
        boolean byDefault = lockedByDefault(type);
        if (value == null) return byDefault;
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        return switch (text) {
            case "open" -> false;
            case "locked" -> true;
            default -> {
                warn.accept("Recipe " + fileName + ": yield '" + value + "' is not open or locked. Using "
                        + (byDefault ? "locked" : "open") + ".");
                yield byDefault;
            }
        };
    }
}
