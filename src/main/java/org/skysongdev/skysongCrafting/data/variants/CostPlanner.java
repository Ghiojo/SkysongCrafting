package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Works out which inventory stacks pay an option's cost (pure, so it can be tested). Entries are matched in
 * order and an item counted for one entry isn't counted again for another.
 */
public final class CostPlanner {
    private CostPlanner() {}

    /**
     * One inventory stack as the planner sees it.
     *
     * @param charges the item's charges; {@code -1} when it has none
     */
    public record Stack(int slot, String craftingId, int amount, int charges) {}

    /** What to do to one stack: take {@code amount} items, or {@code charges} charges. */
    public record Take(int slot, int amount, int charges) {}

    /** @param missing the entries the player can't pay, as written; empty when the cost can be paid */
    public record Plan(List<Take> takes, List<String> missing) {
        public boolean affordable() {
            return missing.isEmpty();
        }
    }

    public static Plan plan(List<CostEntry> entries, List<Stack> inventory) {
        Map<Integer, Integer> left = new HashMap<>();
        Map<Integer, Integer> chargesLeft = new HashMap<>();
        for (Stack stack : inventory) {
            left.put(stack.slot(), stack.amount());
            chargesLeft.put(stack.slot(), stack.charges());
        }
        List<Take> takes = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (CostEntry entry : entries) {
            // what this entry counted: slot -> items, slot -> charges; given back if the entry can't be paid
            Map<Integer, Integer> items = new java.util.LinkedHashMap<>();
            Map<Integer, Integer> charges = new java.util.LinkedHashMap<>();
            int need = entry.amount();
            ConsumptionRule.Kind kind = entry.rule().getKind();
            for (Stack stack : inventory) {
                if (need <= 0) break;
                if (stack.craftingId() == null || !entry.ids().contains(stack.craftingId().toLowerCase(java.util.Locale.ROOT))) continue;
                int available = left.get(stack.slot());
                if (available <= 0) continue;
                if (kind == ConsumptionRule.Kind.CHARGES) {
                    // one item pays the charges; the stack's charges are shared, as SkysongItems keeps them
                    int have = chargesLeft.get(stack.slot());
                    if (have < entry.rule().getCharges()) continue;
                    chargesLeft.put(stack.slot(), have - entry.rule().getCharges());
                    charges.merge(stack.slot(), entry.rule().getCharges(), Integer::sum);
                    need -= 1;
                    continue;
                }
                int counted = Math.min(available, need);
                left.put(stack.slot(), available - counted);   // can't count for another entry
                items.merge(stack.slot(), counted, Integer::sum);
                need -= counted;
            }
            if (need > 0) {
                missing.add(entry.written());
                items.forEach((slot, n) -> left.merge(slot, n, Integer::sum));
                charges.forEach((slot, n) -> chargesLeft.merge(slot, n, Integer::sum));
                continue;
            }
            if (kind == ConsumptionRule.Kind.CONSUME) items.forEach((slot, n) -> takes.add(new Take(slot, n, 0)));
            if (kind == ConsumptionRule.Kind.CHARGES) charges.forEach((slot, n) -> takes.add(new Take(slot, 0, n)));
        }
        return new Plan(takes, missing);
    }
}
