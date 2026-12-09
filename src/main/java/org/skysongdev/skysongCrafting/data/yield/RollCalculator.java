package org.skysongdev.skysongCrafting.data.yield;

import org.skysongdev.skysongCrafting.api.RollEntry;
import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.RollRange;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleSupplier;

/**
 * Turns the modifiers of a {@link org.skysongdev.skysongCrafting.api.CraftRollEvent} into what a random
 * output rolls with. Knows nothing about Bukkit, so it is unit-tested.
 */
public final class RollCalculator {
    private RollCalculator() {
    }

    /**
     * What to roll.
     *
     * @param chances   one chance per entry, in entry order, adding up to 1 (all 0 when the base chances are 0)
     * @param rolls     the roll range, 0 or more, min never above max
     * @param applied   the modifiers that changed something, in the order they were added
     * @param fellBack  true when every adjusted weight was 0 and the base chances are used instead
     */
    public record Plan(List<Double> chances, RollRange rolls, List<RollModifier> applied, boolean fellBack) {
    }

    /** @return the chances scaled to add up to 1; all 0 when they add up to 0 or less */
    public static List<Double> normalise(List<? extends Number> weights) {
        double total = 0;
        for (Number weight : weights) total += Math.max(0, weight.doubleValue());
        List<Double> chances = new ArrayList<>();
        for (Number weight : weights) chances.add(total <= 0 ? 0 : Math.max(0, weight.doubleValue()) / total);
        return chances;
    }

    /** The plan with no modifiers: the base chances and the base range, made safe. */
    public static Plan base(List<RollEntry> entries, RollRange baseRolls) {
        return plan(entries, baseRolls, List.of());
    }

    public static Plan plan(List<RollEntry> entries, RollRange baseRolls, List<RollModifier> modifiers) {
        List<RollModifier> applied = new ArrayList<>();
        double[] weights = new double[entries.size()];
        for (int i = 0; i < entries.size(); i++) weights[i] = entries.get(i).baseChance();

        int min = baseRolls.min();
        int max = baseRolls.max();
        for (RollModifier modifier : modifiers) {
            boolean matched = false;
            switch (modifier) {
                case RollModifier.Weight weight -> {
                    for (int i = 0; i < entries.size(); i++) {
                        if (entries.get(i).outputTags().stream().anyMatch(weight.outputTags()::contains)) {
                            weights[i] *= weight.factor();
                            matched = true;
                        }
                    }
                }
                case RollModifier.WeightOf weightOf -> {
                    for (int i = 0; i < entries.size(); i++) {
                        if (entries.get(i).index() == weightOf.index()) {
                            weights[i] *= weightOf.factor();
                            matched = true;
                        }
                    }
                }
                case RollModifier.Rolls rolls -> {
                    min = saturatedAdd(min, rolls.extraMin());
                    max = saturatedAdd(max, rolls.extraMax());
                    matched = true;
                }
            }
            if (matched) applied.add(modifier);
        }

        List<Double> adjusted = new ArrayList<>();
        for (double weight : weights) adjusted.add(weight);
        List<Double> chances = normalise(adjusted);
        boolean fellBack = false;
        if (chances.stream().allMatch(c -> c == 0) && entries.stream().anyMatch(e -> e.baseChance() > 0)) {
            chances = normalise(entries.stream().map(RollEntry::baseChance).toList());
            fellBack = true;
        }

        min = Math.max(0, min);
        max = Math.max(min, max);
        return new Plan(List.copyOf(chances), new RollRange(min, max), List.copyOf(applied), fellBack);
    }

    private static int saturatedAdd(int a, int b) {
        long sum = (long) a + b;
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, sum));
    }

    /** @return how many rolls, each count in the range equally likely */
    public static int rollCount(RollRange range, DoubleSupplier random) {
        long span = (long) range.max() - range.min() + 1;
        return (int) Math.min(range.max(), range.min() + (long) Math.floor(random.getAsDouble() * span));
    }

    /**
     * Picks an entry for one roll.
     *
     * @param chances chances adding up to 1
     * @param roll    a number in [0, 1)
     * @return the picked entry's position in {@code chances}, or -1 when every chance is 0
     */
    public static int pick(List<Double> chances, double roll) {
        double cumulative = 0;
        int lastPositive = -1;
        for (int i = 0; i < chances.size(); i++) {
            if (chances.get(i) <= 0) continue;
            lastPositive = i;
            cumulative += chances.get(i);
            if (roll < cumulative) return i;
        }
        return lastPositive; // rounding left the total a hair under 1
    }
}
