package org.skysongdev.skysongCrafting.data.yield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.RollEntry;
import org.skysongdev.skysongCrafting.api.RollModifier;
import org.skysongdev.skysongCrafting.api.RollRange;
import org.skysongdev.skysongCrafting.api.YieldSource;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Weight factors, re-normalising, the all-zero fallback, roll ranges and picking. */
class RollCalculatorTest {
    private static final YieldSource FARM = new YieldSource("SkysongEconomy", "<green>Greenfield Farm");
    // flax 0.5, flax waste 0.5 (tagged undesirable), seeds at file index 3 (index 2 was skipped at load)
    private static final List<RollEntry> ENTRIES = List.of(
            new RollEntry(0, "flax", 0.5, Set.of("textiles")),
            new RollEntry(1, "flax_waste", 0.25, Set.of("undesirable")),
            new RollEntry(3, "seeds", 0.25, Set.of()));
    private static final RollRange ONE = new RollRange(1, 1);

    private static void assertChances(List<Double> expected, List<Double> actual) {
        assertEquals(expected.size(), actual.size());
        for (int i = 0; i < expected.size(); i++) assertEquals(expected.get(i), actual.get(i), 1e-9, "entry " + i);
    }

    @Test
    void noModifiersKeepsTheBaseChancesAndRange() {
        RollCalculator.Plan plan = RollCalculator.base(ENTRIES, new RollRange(1, 3));
        assertChances(List.of(0.5, 0.25, 0.25), plan.chances());
        assertEquals(new RollRange(1, 3), plan.rolls());
        assertTrue(plan.applied().isEmpty());
        assertFalse(plan.fellBack());
    }

    @Test
    void weightsMultiplyAndRenormalise() {
        RollModifier undesirable = new RollModifier.Weight(FARM, Set.of("undesirable"), 0.6);
        RollModifier seeds = new RollModifier.WeightOf(FARM, 3, 2);
        RollModifier unknown = new RollModifier.Weight(FARM, Set.of("gems"), 5);
        RollCalculator.Plan plan = RollCalculator.plan(ENTRIES, ONE, List.of(undesirable, seeds, unknown));

        // weights 0.5, 0.15, 0.5 -> total 1.15
        assertChances(List.of(0.5 / 1.15, 0.15 / 1.15, 0.5 / 1.15), plan.chances());
        assertEquals(List.of(undesirable, seeds), plan.applied(), "a weight matching no entry did not apply");
    }

    @Test
    void factorsOnTheSameEntryMultiply() {
        RollCalculator.Plan plan = RollCalculator.plan(ENTRIES, ONE, List.of(
                new RollModifier.Weight(FARM, Set.of("undesirable"), 0.5),
                new RollModifier.WeightOf(FARM, 1, 0.5)));
        assertChances(List.of(0.5 / 0.8125, 0.0625 / 0.8125, 0.25 / 0.8125), plan.chances());
    }

    @Test
    void allWeightsZeroFallsBackToBaseChances() {
        RollCalculator.Plan plan = RollCalculator.plan(ENTRIES, ONE, List.of(
                new RollModifier.Weight(FARM, Set.of("textiles", "undesirable"), 0),
                new RollModifier.WeightOf(FARM, 3, 0)));
        assertTrue(plan.fellBack());
        assertChances(List.of(0.5, 0.25, 0.25), plan.chances());
    }

    @Test
    void rollsAreAddedAndClamped() {
        assertEquals(new RollRange(2, 5), RollCalculator.plan(ENTRIES, new RollRange(1, 2), List.of(
                new RollModifier.Rolls(FARM, 1, 2), new RollModifier.Rolls(FARM, 0, 1))).rolls());
        assertEquals(new RollRange(0, 0), RollCalculator.plan(ENTRIES, new RollRange(1, 2), List.of(
                new RollModifier.Rolls(FARM, -5, -5))).rolls());
        assertEquals(new RollRange(3, 3), RollCalculator.plan(ENTRIES, new RollRange(1, 2), List.of(
                new RollModifier.Rolls(FARM, 2, 0))).rolls(), "min never above max");
        assertEquals(new RollRange(3, 3), RollCalculator.base(ENTRIES, new RollRange(3, 1)).rolls(), "a reversed file range is made safe");
    }

    @Test
    void rollCountAndPick() {
        assertEquals(1, RollCalculator.rollCount(new RollRange(1, 3), () -> 0.0));
        assertEquals(3, RollCalculator.rollCount(new RollRange(1, 3), () -> 0.9999));
        assertEquals(0, RollCalculator.rollCount(new RollRange(0, 0), () -> 0.5));

        List<Double> chances = List.of(0.5, 0.0, 0.5);
        assertEquals(0, RollCalculator.pick(chances, 0.0));
        assertEquals(0, RollCalculator.pick(chances, 0.4999));
        assertEquals(2, RollCalculator.pick(chances, 0.5));
        assertEquals(1, RollCalculator.pick(List.of(0.5, 0.4999999), 0.99999999), "a total a hair under 1 still picks");
        assertEquals(-1, RollCalculator.pick(List.of(0.0, 0.0), 0.3));
    }

    @Test
    void invalidModifiersThrow() {
        assertThrows(IllegalArgumentException.class, () -> new RollModifier.Weight(FARM, Set.of("x"), -1));
        assertThrows(IllegalArgumentException.class, () -> new RollModifier.Weight(FARM, Set.of(), 1));
        assertThrows(IllegalArgumentException.class, () -> new RollModifier.WeightOf(FARM, -1, 1));
        assertThrows(IllegalArgumentException.class, () -> new RollModifier.WeightOf(FARM, 0, Double.NaN));
    }
}
