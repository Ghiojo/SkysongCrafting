package org.skysongdev.skysongCrafting.api;

import java.util.Objects;
import java.util.Set;

/**
 * One change to how a {@code random} output rolls, added by a listener of {@link CraftRollEvent}.
 *
 * @since 1.2.0
 */
public sealed interface RollModifier {
    /** @return who added it */
    YieldSource source();

    /**
     * Multiplies the weight of every entry having at least one of these output tags. An entry matched by
     * several weight modifiers gets all their factors.
     *
     * @param source     who added it
     * @param outputTags output tags (expanded, so groups work); not empty
     * @param factor     0 or more; 0 means the entry is never picked
     */
    record Weight(YieldSource source, Set<String> outputTags, double factor) implements RollModifier {
        public Weight {
            Objects.requireNonNull(source, "source");
            outputTags = Set.copyOf(Objects.requireNonNull(outputTags, "outputTags"));
            if (outputTags.isEmpty()) throw new IllegalArgumentException("weight needs at least one output tag");
            checkFactor(factor);
        }
    }

    /**
     * Multiplies the weight of one entry.
     *
     * @param source who added it
     * @param index  the entry's position in {@code output_items}, from 0
     * @param factor 0 or more
     */
    record WeightOf(YieldSource source, int index, double factor) implements RollModifier {
        public WeightOf {
            Objects.requireNonNull(source, "source");
            if (index < 0) throw new IllegalArgumentException("entry index must be 0 or more, got " + index);
            checkFactor(factor);
        }
    }

    /**
     * Adds to the number of rolls: {@code extraMin} to the fewest and {@code extraMax} to the most. Negative
     * values take rolls away.
     *
     * @param source   who added it
     * @param extraMin added to the fewest rolls
     * @param extraMax added to the most rolls
     */
    record Rolls(YieldSource source, int extraMin, int extraMax) implements RollModifier {
        public Rolls {
            Objects.requireNonNull(source, "source");
        }
    }

    private static void checkFactor(double factor) {
        if (!Double.isFinite(factor) || factor < 0) {
            throw new IllegalArgumentException("a weight factor must be a finite number, 0 or more, got " + factor);
        }
    }
}
