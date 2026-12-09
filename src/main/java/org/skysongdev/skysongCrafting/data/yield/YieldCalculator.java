package org.skysongdev.skysongCrafting.data.yield;

import org.skysongdev.skysongCrafting.api.YieldModifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

/**
 * Turns the modifiers of a {@link org.skysongdev.skysongCrafting.api.CraftYieldEvent} into amounts.
 * Knows nothing about Bukkit, so it is unit-tested.
 */
public final class YieldCalculator {
    private YieldCalculator() {
    }

    /**
     * One result's outcome.
     *
     * @param exact       the amount before rounding and clamping (the base amount when nothing applied)
     * @param finalAmount the amount the player gets
     * @param applied     the modifiers used, in the order they were added
     */
    public record Outcome(double exact, int finalAmount, List<YieldModifier> applied) {
    }

    /**
     * One result as the calculator needs it. Plain values, not the API's {@code YieldResult}, which holds an
     * {@code ItemStack} that can't be made without a running server (so tests couldn't build one).
     *
     * @param baseAmount how many the recipe gives without modifiers
     * @param outputTags the entry's output tags, expanded
     * @param entryIndex the entry's index, or -1 for composite
     */
    public record Result(int baseAmount, Set<String> outputTags, int entryIndex) {
    }

    /** @return the modifiers that apply to this result, in order; none when the yield is locked */
    public static List<YieldModifier> applicable(Result result, List<YieldModifier> modifiers, boolean locked) {
        List<YieldModifier> applied = new ArrayList<>();
        if (locked) return applied;
        for (YieldModifier modifier : modifiers) {
            if (modifier.filter().matches(result.outputTags(), result.entryIndex())) applied.add(modifier);
        }
        return applied;
    }

    /** {@code base × Π(multiply) × (1 + Σpercent / 100) + Σflat}. */
    public static double exact(int base, List<YieldModifier> applied) {
        double factor = 1;
        double percent = 0;
        double flat = 0;
        for (YieldModifier modifier : applied) {
            switch (modifier.kind()) {
                case MULTIPLY -> factor *= modifier.value();
                case PERCENT -> percent += modifier.value();
                case FLAT -> flat += modifier.value();
            }
        }
        return base * factor * (1 + percent / 100) + flat;
    }

    /** The highest amount a modified result may reach: {@code max(min_amount, floor(base × max_multiplier))}. */
    public static int cap(int base, YieldSettings settings) {
        double cap = Math.floor(base * settings.maxMultiplier());
        return (int) Math.max(settings.minAmount(), Math.min(cap, Integer.MAX_VALUE));
    }

    /** Clamps a rounded amount to {@code [min_amount, cap]}. */
    public static int clamp(long amount, int base, YieldSettings settings) {
        return (int) Math.max(settings.minAmount(), Math.min(amount, cap(base, settings)));
    }

    /**
     * Works out one result. A result no modifier matches keeps exactly its base amount and is never clamped.
     *
     * @param random numbers in [0, 1) for {@link YieldRounding#CHANCE}
     */
    public static Outcome compute(Result result, List<YieldModifier> modifiers, boolean locked,
                                  YieldSettings settings, DoubleSupplier random) {
        List<YieldModifier> applied = applicable(result, modifiers, locked);
        int base = result.baseAmount();
        if (applied.isEmpty()) return new Outcome(base, base, applied);
        double exact = exact(base, applied);
        return new Outcome(exact, clamp(settings.rounding().round(exact, random), base, settings), applied);
    }

    /**
     * Splits an amount into stacks no larger than the item's maximum stack size.
     *
     * @return the stack amounts, largest first; empty for 0 or less
     */
    public static List<Integer> splitStacks(int amount, int maxStackSize) {
        int max = Math.max(1, maxStackSize);
        List<Integer> stacks = new ArrayList<>();
        for (int left = amount; left > 0; left -= max) stacks.add(Math.min(left, max));
        return stacks;
    }
}
