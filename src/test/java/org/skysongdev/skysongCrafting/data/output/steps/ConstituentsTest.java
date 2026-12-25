package org.skysongdev.skysongCrafting.data.output.steps;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.skysongdev.skysongCrafting.data.output.steps.Constituents.From.*;
import static org.skysongdev.skysongCrafting.data.output.steps.Constituents.Nested.*;

class ConstituentsTest {
    private static final List<Constituents.Input> STEW = List.of(
            new Constituents.Input("cooking_pot", "vessel", ConsumptionRule.KEEP_ITEM, List.of()),
            new Constituents.Input("Carrot", "ingredients", ConsumptionRule.CONSUME_ONE, List.of()),
            new Constituents.Input("carrot", "ingredients", null, List.of()),
            new Constituents.Input("tomato_sauce", "ingredients", ConsumptionRule.CONSUME_ONE, List.of("tomato", "salt")),
            new Constituents.Input("salt_shaker", "seasoning", ConsumptionRule.charges(1), List.of()),
            new Constituents.Input(null, "ingredients", ConsumptionRule.CONSUME_ONE, List.of()));

    @Test
    void consumedInputsFlattenedByDefault() {
        assertEquals(List.of("carrot", "carrot", "tomato", "salt"), Constituents.list(STEW, CONSUMED, FLATTEN, Set.of()),
                "!keep and ^N inputs skipped, repeats kept, sauce replaced by what it was made of, ids without a crafting id skipped");
    }

    @Test
    void allInputsAndKeptNesting() {
        assertEquals(List.of("cooking_pot", "carrot", "carrot", "tomato_sauce", "salt_shaker"), Constituents.list(STEW, ALL, KEEP, Set.of()));
    }

    @Test
    void variantCostsAreListedById() {
        List<Constituents.Input> paid = List.of(new Constituents.Input("Silver_Platter", null, null, List.of()),
                new Constituents.Input("fresh_herbs", null, null, List.of()));
        assertEquals(List.of("silver_platter", "fresh_herbs"), Constituents.list(paid, ALL, KEEP, Set.of()));
    }

    @Test
    void rolesNarrowTheInputs() {
        assertEquals(List.of("cooking_pot"), Constituents.list(STEW, ALL, FLATTEN, Set.of("Vessel")));
        assertEquals(List.of(), Constituents.list(STEW, CONSUMED, FLATTEN, Set.of("vessel")));
    }
}
