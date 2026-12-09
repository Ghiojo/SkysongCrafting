package org.skysongdev.skysongCrafting.api;

import java.util.Objects;

/**
 * One change to how much a craft makes, added by a listener of {@link CraftYieldEvent}.
 *
 * <p>For each result, SkysongCrafting combines the modifiers whose filter matches it:
 * {@code base × (product of MULTIPLY) × (1 + (sum of PERCENT) / 100) + (sum of FLAT)}, then rounds
 * and clamps the outcome (see {@link CraftYieldEvent}).
 *
 * @param source who added it
 * @param filter which results it applies to
 * @param kind   how {@code value} is used
 * @param value  the percentage, flat amount or factor
 * @since 1.2.0
 */
public record YieldModifier(YieldSource source, ResultFilter filter, Kind kind, double value) {
    public YieldModifier {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(filter, "filter");
        Objects.requireNonNull(kind, "kind");
        if (!Double.isFinite(value)) throw new IllegalArgumentException("value must be a finite number, got " + value);
        if (kind == Kind.MULTIPLY && value < 0) throw new IllegalArgumentException("a multiply factor must be 0 or more, got " + value);
    }

    /** How a modifier's value changes the amount. */
    public enum Kind {
        /** Adds a percentage of the base: {@code +50} is 50% more, {@code -25} is 25% less. Percentages add up. */
        PERCENT,
        /** Adds a fixed amount after the percentages (negative takes away). Flat amounts add up. */
        FLAT,
        /** Multiplies the base by a factor of 0 or more. Factors multiply together. */
        MULTIPLY
    }
}
