package org.skysongdev.skysongCrafting.data.yield;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.ResultFilter;
import org.skysongdev.skysongCrafting.api.YieldModifier;
import org.skysongdev.skysongCrafting.api.YieldResult;
import org.skysongdev.skysongCrafting.api.YieldSource;

import java.util.List;
import java.util.Set;
import java.util.function.DoubleSupplier;

import static org.junit.jupiter.api.Assertions.*;

/** The yield formula, rounding, clamping and stack splitting. */
class YieldCalculatorTest {
    private static final YieldSource SHOP = new YieldSource("SkysongEconomy", "<gold>Ironhand Smithy");
    private static final YieldSettings DEFAULTS = YieldSettings.DEFAULT; // chance, min 1, max ×4
    private static final DoubleSupplier NEVER = () -> 0.999; // chance rounding goes down unless the fraction is ~1
    private static final DoubleSupplier ALWAYS = () -> 0.0;  // chance rounding goes up on any fraction

    private static YieldResult result(int base, int entry, String... tags) {
        return new YieldResult(new ItemStack(Material.STONE), base, Set.of(tags), entry);
    }

    private static YieldModifier mod(YieldModifier.Kind kind, double value, ResultFilter filter) {
        return new YieldModifier(SHOP, filter, kind, value);
    }

    private static YieldModifier mod(YieldModifier.Kind kind, double value) {
        return mod(kind, value, ResultFilter.all());
    }

    @Test
    void noModifiersKeepsTheExactBaseAmountEvenOutsideTheLimits() {
        YieldSettings strict = new YieldSettings(YieldRounding.CHANCE, 5, 1.0);
        YieldCalculator.Outcome outcome = YieldCalculator.compute(result(2, 0), List.of(), false, strict, ALWAYS);
        assertEquals(2, outcome.finalAmount(), "min_amount 5 does not touch an unmodified result");
        assertTrue(outcome.applied().isEmpty());
    }

    @Test
    void formulaMultipliesThenAddsPercentsThenFlat() {
        List<YieldModifier> mods = List.of(
                mod(YieldModifier.Kind.MULTIPLY, 2), mod(YieldModifier.Kind.MULTIPLY, 1.5),
                mod(YieldModifier.Kind.PERCENT, 50), mod(YieldModifier.Kind.PERCENT, -25),
                mod(YieldModifier.Kind.FLAT, 1), mod(YieldModifier.Kind.FLAT, 0.5));
        // 4 × 3 × 1.25 + 1.5 = 16.5
        assertEquals(16.5, YieldCalculator.exact(4, mods), 1e-9);
        YieldSettings roomy = new YieldSettings(YieldRounding.DOWN, 1, 10);
        assertEquals(16, YieldCalculator.compute(result(4, 0), mods, false, roomy, NEVER).finalAmount());
    }

    @Test
    void roundingModes() {
        assertEquals(2, YieldRounding.DOWN.round(2.9, NEVER));
        assertEquals(3, YieldRounding.UP.round(2.1, NEVER));
        assertEquals(3, YieldRounding.NEAREST.round(2.5, NEVER));
        assertEquals(2, YieldRounding.NEAREST.round(2.49, NEVER));
        assertEquals(2, YieldRounding.CHANCE.round(2.5, () -> 0.5));
        assertEquals(3, YieldRounding.CHANCE.round(2.5, () -> 0.49));
        assertEquals(3, YieldRounding.CHANCE.round(3.0, ALWAYS), "a whole number never rounds up");
        assertEquals(YieldRounding.UP, YieldRounding.fromConfig(" Up ").orElseThrow());
        assertTrue(YieldRounding.fromConfig("sideways").isEmpty());
    }

    @Test
    void chanceRoundingAveragesToTheExactAmount() {
        java.util.Random random = new java.util.Random(42);
        long total = 0;
        for (int i = 0; i < 100_000; i++) total += YieldRounding.CHANCE.round(1.5, random::nextDouble);
        assertEquals(1.5, total / 100_000.0, 0.01);
    }

    @Test
    void clampedToMinAmountAndMaxMultiplier() {
        assertEquals(1, YieldCalculator.compute(result(3, 0), List.of(mod(YieldModifier.Kind.PERCENT, -100)), false, DEFAULTS, NEVER).finalAmount());
        assertEquals(1, YieldCalculator.compute(result(3, 0), List.of(mod(YieldModifier.Kind.FLAT, -50)), false, DEFAULTS, NEVER).finalAmount());
        assertEquals(12, YieldCalculator.compute(result(3, 0), List.of(mod(YieldModifier.Kind.MULTIPLY, 100)), false, DEFAULTS, NEVER).finalAmount());
        YieldSettings zeroMin = new YieldSettings(YieldRounding.DOWN, 0, 4);
        assertEquals(0, YieldCalculator.compute(result(3, 0), List.of(mod(YieldModifier.Kind.MULTIPLY, 0)), false, zeroMin, NEVER).finalAmount());
        // cap = max(min_amount, floor(base × max_multiplier))
        assertEquals(1, YieldCalculator.cap(1, new YieldSettings(YieldRounding.DOWN, 1, 0.5)));
        assertEquals(4, YieldCalculator.cap(3, new YieldSettings(YieldRounding.DOWN, 1, 1.5)));
    }

    @Test
    void filtersPickTheResults() {
        YieldResult nails = result(4, 0, "nails", "bulk_goods");
        YieldResult flax = result(2, 1, "undesirable");
        YieldResult composite = result(1, -1);
        YieldModifier bulk = mod(YieldModifier.Kind.PERCENT, 50, ResultFilter.withOutputTag("bulk_goods"));
        YieldModifier second = mod(YieldModifier.Kind.FLAT, 1, ResultFilter.entry(1));
        List<YieldModifier> mods = List.of(bulk, second);

        assertEquals(List.of(bulk), YieldCalculator.applicable(nails, mods, false));
        assertEquals(List.of(second), YieldCalculator.applicable(flax, mods, false));
        assertTrue(YieldCalculator.applicable(composite, mods, false).isEmpty());
        assertEquals(6, YieldCalculator.compute(nails, mods, false, DEFAULTS, NEVER).finalAmount());
        assertEquals(3, YieldCalculator.compute(flax, mods, false, DEFAULTS, NEVER).finalAmount());
    }

    @Test
    void lockedYieldIgnoresAmountModifiers() {
        YieldCalculator.Outcome outcome = YieldCalculator.compute(result(1, 0), List.of(mod(YieldModifier.Kind.MULTIPLY, 3)), true, DEFAULTS, NEVER);
        assertEquals(1, outcome.finalAmount());
        assertTrue(outcome.applied().isEmpty());
    }

    @Test
    void splitsIntoMaxSizeStacks() {
        assertEquals(List.of(64, 64, 22), YieldCalculator.splitStacks(150, 64));
        assertEquals(List.of(16), YieldCalculator.splitStacks(16, 16));
        assertEquals(List.of(1, 1, 1), YieldCalculator.splitStacks(3, 1));
        assertTrue(YieldCalculator.splitStacks(0, 64).isEmpty());
    }
}
