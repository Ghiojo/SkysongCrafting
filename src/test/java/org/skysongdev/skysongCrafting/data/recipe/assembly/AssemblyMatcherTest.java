package org.skysongdev.skysongCrafting.data.recipe.assembly;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.recipe.ConsumptionRule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AssemblyMatcherTest {

    private static InputRole role(String name, int min, int max, boolean distinct, String... ids) {
        Map<String, ConsumptionRule> accepted = new LinkedHashMap<>();
        for (String id : ids) accepted.put(id, ConsumptionRule.CONSUME_ONE);
        return new InputRole(name, accepted, min, max, distinct, List.of());
    }

    private static final InputRole VESSEL = role("vessel", 1, 1, false, "wooden_bowl");
    private static final InputRole INGREDIENTS = role("ingredients", 1, 5, true, "carrot", "onion", "trout");
    private static final List<InputRole> COOKING = List.of(VESSEL, INGREDIENTS);
    private static final AssemblyMatcher.WhereCheck ALL_PASS = (slot, r) -> true;

    /** A 25-slot grid with the given ids from the first slot on, the rest empty. */
    private static List<String> grid(String... ids) {
        List<String> slots = new ArrayList<>(Arrays.asList(new String[25]));
        for (int i = 0; i < ids.length; i++) slots.set(i, ids[i]);
        return slots;
    }

    private static AssemblyMatcher.Assignment match(List<String> grid) {
        return AssemblyMatcher.match(grid, Set.of(), COOKING, ALL_PASS);
    }

    @Test
    void anyPositionMatches() {
        List<String> slots = grid();
        slots.set(24, "carrot");
        slots.set(7, "wooden_bowl");
        slots.set(12, "onion");
        AssemblyMatcher.Assignment assignment = match(slots);
        assertNotNull(assignment);
        assertEquals(List.of(7), assignment.slotsOf(0));
        assertEquals(List.of(12, 24), assignment.slotsOf(1));
        assertEquals(List.of(7, 12, 24), assignment.occupiedSlots());
        assertEquals(-1, assignment.roleOf(0));
    }

    @Test
    void idsAreCaseInsensitive() {
        assertNotNull(match(grid("Wooden_Bowl", "CARROT")));
    }

    @Test
    void countsMustBeInRange() {
        assertNull(match(grid("carrot")), "no vessel");
        assertNull(match(grid("wooden_bowl")), "no ingredient");
        assertNull(match(grid("wooden_bowl", "wooden_bowl", "carrot")), "two vessels");
        InputRole many = role("ingredients", 1, 2, false, "carrot", "onion", "trout");
        assertNull(AssemblyMatcher.match(grid("wooden_bowl", "carrot", "onion", "trout"), Set.of(), List.of(VESSEL, many), ALL_PASS));
    }

    @Test
    void distinctRefusesTheSameIdTwice() {
        assertNull(match(grid("wooden_bowl", "carrot", "carrot")));
        InputRole repeatable = role("ingredients", 1, 5, false, "carrot");
        assertNotNull(AssemblyMatcher.match(grid("wooden_bowl", "carrot", "carrot"), Set.of(), List.of(VESSEL, repeatable), ALL_PASS));
    }

    @Test
    void anItemNoRoleAcceptsMeansNoMatch() {
        assertNull(match(grid("wooden_bowl", "carrot", "iron_ingot")));
    }

    @Test
    void anItemWithoutCraftingIdMeansNoMatch() {
        assertNull(AssemblyMatcher.match(grid("wooden_bowl", "carrot"), Set.of(5), COOKING, ALL_PASS));
    }

    @Test
    void emptyGridNeverMatches() {
        InputRole optional = role("extras", 0, 3, false, "salt");
        assertNull(AssemblyMatcher.match(grid(), Set.of(), List.of(optional), ALL_PASS));
    }

    @Test
    void firstRoleInFileOrderTakesAnOverlappingId() {
        InputRole garnish = role("garnish", 0, 1, false, "carrot");
        InputRole ingredients = role("ingredients", 1, 5, false, "carrot", "onion");
        AssemblyMatcher.Assignment assignment = AssemblyMatcher.match(grid("carrot", "onion"), Set.of(), List.of(garnish, ingredients), ALL_PASS);
        assertNotNull(assignment);
        assertEquals(List.of(0), assignment.slotsOf(0));
        assertEquals(List.of(1), assignment.slotsOf(1));
    }

    @Test
    void failedWhereCheckPassesTheItemToTheNextRole() {
        InputRole fresh = role("fresh", 0, 5, false, "carrot");
        InputRole any = role("any", 0, 5, false, "carrot");
        AssemblyMatcher.WhereCheck onlySlotZeroIsFresh = (slot, r) -> r != fresh || slot == 0;
        AssemblyMatcher.Assignment assignment = AssemblyMatcher.match(grid("carrot", "carrot"), Set.of(), List.of(fresh, any), onlySlotZeroIsFresh);
        assertNotNull(assignment);
        assertEquals(List.of(0), assignment.slotsOf(0));
        assertEquals(List.of(1), assignment.slotsOf(1));
        assertNull(AssemblyMatcher.match(grid("carrot"), Set.of(), List.of(fresh), (slot, r) -> false));
    }

    @Test
    void roleRefusesBadRanges() {
        assertThrows(IllegalArgumentException.class, () -> role("x", 2, 1, false, "a"));
        assertThrows(IllegalArgumentException.class, () -> role("x", 0, 26, false, "a"));
        assertThrows(IllegalArgumentException.class, () -> role("x", 1, 1, false));
    }
}
