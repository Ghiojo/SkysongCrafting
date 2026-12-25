package org.skysongdev.skysongCrafting.data.output.utils;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.api.AssemblyBudget;
import org.skysongdev.skysongCrafting.data.MarkedItem;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.data.StepData;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** marked:*, role:NAME:N / role:NAME:* and budget:ID placeholders. No ItemStacks: items are null, data is uuid. */
class GatheringPlaceholderTest {
    private static final List<String> ROLES = Arrays.asList("vessel", "ingredients", "ingredients", null, "Ingredients");

    private static StepData data() {
        ArrayList<MarkedItem> marked = new ArrayList<>();
        for (int i = 0; i < ROLES.size(); i++) marked.add(new MarkedItem(i, null, ROLES.get(i)));
        StepData data = new StepData(marked, null, new ArrayList<>());
        data.setBudgets(Map.of("meal_space", new AssemblyBudget("meal_space", "Meal space", 3, 5, 1)));
        return data;
    }

    @Test
    void selectionsByRole() throws OutputException {
        assertEquals(List.of(0, 1, 2, 3, 4), MarkedSelection.select("marked:*", ROLES));
        assertEquals(List.of(1, 2, 4), MarkedSelection.select("role:ingredients:*", ROLES), "role names ignore case");
        assertEquals(List.of(2), MarkedSelection.select("role:ingredients:1", ROLES));
        assertEquals(List.of(0), MarkedSelection.select("role:vessel:0", ROLES));
        assertEquals(List.of(), MarkedSelection.select("role:garnish:*", ROLES), "a role that took nothing gathers nothing");
        assertThrows(OutputException.class, () -> MarkedSelection.select("role:vessel:1", ROLES));
        assertThrows(OutputException.class, () -> MarkedSelection.select("role:vessel:-1", ROLES));
        assertThrows(OutputException.class, () -> MarkedSelection.select("role:vessel", ROLES));
        assertTrue(MarkedSelection.isGather("marked:*"));
        assertTrue(MarkedSelection.isGather("role:ingredients:*"));
        assertFalse(MarkedSelection.isGather("role:ingredients:0"));
        assertFalse(MarkedSelection.isGather("marked:0"));
    }

    @Test
    void gatheringReadsEveryItemIntoOneArray() throws OutputException {
        PlaceholderParser.Resolved all = PlaceholderParser.resolveValues("marked:*;uuid", data());
        assertTrue(all.array());
        assertEquals(5, all.values().size());
        PlaceholderParser.Resolved ingredients = PlaceholderParser.resolveValues("role:ingredients:*;uuid", data());
        assertEquals(3, ingredients.values().size());
        PlaceholderParser.Resolved none = PlaceholderParser.resolveValues("role:garnish:*;uuid", data());
        assertTrue(none.array());
        assertEquals(List.of(), none.values());
    }

    @Test
    void budgetsAreReadAsCheckedBeforeTheCraft() throws OutputException {
        assertEquals("3", PlaceholderParser.resolve("budget:meal_space;used", data()));
        assertEquals("5", PlaceholderParser.resolve("budget:meal_space;capacity", data()));
        assertEquals("2", PlaceholderParser.resolve("budget:meal_space;left", data()));
        assertEquals("1", PlaceholderParser.resolve("budget:meal_space;minimum", data()));
        assertEquals(3f, PlaceholderParser.resolveFloat("budget:meal_space;used", data(), "x"));
        assertThrows(OutputException.class, () -> PlaceholderParser.resolve("budget:heat;used", data()));
        assertThrows(OutputException.class, () -> PlaceholderParser.resolve("budget:meal_space;size", data()));
        StepData noBudgets = new StepData(new ArrayList<>(), null, new ArrayList<>());
        OutputException e = assertThrows(OutputException.class, () -> PlaceholderParser.resolve("budget:meal_space;used", noBudgets));
        assertTrue(e.getMessage().contains("assembly recipe"));
    }
}
