package org.skysongdev.skysongCrafting.data.yield;

import java.util.function.Consumer;

/**
 * The {@code yield:} section of config.yml: SkysongCrafting's own safety rules for yield modifiers.
 *
 * @param rounding      how fractions become whole numbers
 * @param minAmount     no modified result goes below this (0 lets a result disappear)
 * @param maxMultiplier no modified result goes above {@code base × maxMultiplier}
 */
public record YieldSettings(YieldRounding rounding, int minAmount, double maxMultiplier) {
    /** The defaults, used for every key config.yml leaves out. */
    public static final YieldSettings DEFAULT = new YieldSettings(YieldRounding.CHANCE, 1, 4.0);

    private static volatile YieldSettings current = DEFAULT;

    /** @return the settings of the last load */
    public static YieldSettings current() {
        return current;
    }

    public static void setCurrent(YieldSettings settings) {
        current = settings;
    }

    /**
     * Reads the three keys. A missing key uses its default silently; a bad value is warned about and uses
     * its default.
     *
     * @param rounding      the {@code rounding} value, or null
     * @param minAmount     the {@code min_amount} value as YAML loaded it, or null
     * @param maxMultiplier the {@code max_multiplier} value as YAML loaded it, or null
     */
    public static YieldSettings parse(Object rounding, Object minAmount, Object maxMultiplier, Consumer<String> warn) {
        YieldRounding mode = DEFAULT.rounding();
        if (rounding != null) {
            mode = YieldRounding.fromConfig(String.valueOf(rounding)).orElseGet(() -> {
                warn.accept("config.yml: yield.rounding '" + rounding + "' is not chance, down, up or nearest. Using chance.");
                return DEFAULT.rounding();
            });
        }
        int min = DEFAULT.minAmount();
        if (minAmount != null) {
            if (minAmount instanceof Integer value && value >= 0) {
                min = value;
            } else {
                warn.accept("config.yml: yield.min_amount '" + minAmount + "' must be a whole number, 0 or more. Using " + min + ".");
            }
        }
        double max = DEFAULT.maxMultiplier();
        if (maxMultiplier != null) {
            if (maxMultiplier instanceof Number value && Double.isFinite(value.doubleValue()) && value.doubleValue() > 0) {
                max = value.doubleValue();
            } else {
                warn.accept("config.yml: yield.max_multiplier '" + maxMultiplier + "' must be a number above 0. Using " + max + ".");
            }
        }
        return new YieldSettings(mode, min, max);
    }
}
