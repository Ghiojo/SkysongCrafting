package org.skysongdev.skysongCrafting.data.yield;

import java.util.Locale;
import java.util.Optional;
import java.util.function.DoubleSupplier;

/** How a modified amount with a fraction becomes a whole number ({@code yield.rounding} in config.yml). */
public enum YieldRounding {
    /** 2.5 gives 2 or 3 with even odds; 2.2 gives 3 one time in five. The expected value is the exact amount. */
    CHANCE,
    /** Always down: 2.9 gives 2. */
    DOWN,
    /** Always up: 2.1 gives 3. */
    UP,
    /** To the nearest whole number, halves up: 2.5 gives 3. */
    NEAREST;

    /**
     * @param amount the exact amount
     * @param random a source of numbers in [0, 1); only {@link #CHANCE} uses it
     */
    public long round(double amount, DoubleSupplier random) {
        return switch (this) {
            case DOWN -> (long) Math.floor(amount);
            case UP -> (long) Math.ceil(amount);
            case NEAREST -> Math.round(amount);
            case CHANCE -> {
                double floor = Math.floor(amount);
                yield (long) floor + (random.getAsDouble() < amount - floor ? 1 : 0);
            }
        };
    }

    /** @return the mode named in config.yml, ignoring case; empty for an unknown name */
    public static Optional<YieldRounding> fromConfig(String name) {
        if (name == null) return Optional.empty();
        try {
            return Optional.of(valueOf(name.trim().toUpperCase(Locale.ROOT)));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
