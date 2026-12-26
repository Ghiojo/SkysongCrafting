package org.skysongdev.skysongCrafting.data.workstations;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Plain strings stand in for items: unit tests must not create Bukkit ItemStacks. */
class SlotCarryOverTest {

    private static SlotCarryOver.Placement<String> at(int slot, String item) {
        return new SlotCarryOver.Placement<>(slot, item);
    }

    @Test
    void sameLayoutKeepsEveryItemInItsKindOfSlot() {
        SlotCarryOver.Plan<String> plan = SlotCarryOver.plan(List.of("log", "nail"), List.of("plank"),
                List.of(9, 10, 11), List.of(24, 25));

        assertEquals(List.of(at(9, "log"), at(10, "nail"), at(24, "plank")), plan.placements());
        assertEquals(List.of(), plan.leftovers());
    }

    @Test
    void itemsThatDoNotFitTheNewLayoutAreLeftOver() {
        SlotCarryOver.Plan<String> plan = SlotCarryOver.plan(List.of("a", "b", "c"), List.of("x", "y"),
                List.of(19, 20), List.of());

        assertEquals(List.of(at(19, "a"), at(20, "b")), plan.placements());
        assertEquals(List.of("c", "x", "y"), plan.leftovers());
    }

    @Test
    void emptyMenuPlansNothing() {
        SlotCarryOver.Plan<String> plan = SlotCarryOver.plan(List.of(), List.of(), List.of(1, 2), List.of(3));

        assertEquals(List.of(), plan.placements());
        assertEquals(List.of(), plan.leftovers());
    }
}
