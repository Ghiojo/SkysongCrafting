package org.skysongdev.skysongCrafting.api;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** RecipeInfo keeps the 1.1.0 constructor and holds sorted, unmodifiable copies. */
class RecipeInfoTest {
    @Test
    void threeArgumentConstructorStillWorks() {
        RecipeInfo info = new RecipeInfo("shaped/iron_sword", "<gold>Iron Sword", "anvil");
        assertEquals(RecipeInfo.UNKNOWN_TYPE, info.type(), "built without a type");
        assertFalse(info.isAssembly());
        assertTrue(new RecipeInfo("assembly/stew", "Stew", "ANY", Set.of(), Set.of(), List.of(), "ASSEMBLY").isAssembly());
        assertEquals(RecipeInfo.UNKNOWN_TYPE, new RecipeInfo("a", "b", "c", Set.of(), Set.of(), List.of()).type(), "1.2.0 constructor");
        assertTrue(info.ownTags().isEmpty());
        assertTrue(info.tags().isEmpty());
        assertTrue(info.skillRequirements().isEmpty());
    }

    @Test
    void tagsAreSortedUnmodifiableAndContainOwnTags() {
        List<SkillRequirementInfo> skills = new ArrayList<>(List.of(new SkillRequirementInfo("metalworking", "novice")));
        RecipeInfo info = new RecipeInfo("shaped/nails", "Nails", "anvil", Set.of("rope", "nails"), Set.of("bulk_goods"), skills);
        skills.clear();

        assertEquals(List.of("nails", "rope"), List.copyOf(info.ownTags()));
        assertEquals(List.of("bulk_goods", "nails", "rope"), List.copyOf(info.tags()));
        assertTrue(info.hasTag("bulk_goods"));
        assertFalse(info.hasTag("linen"));
        assertEquals(1, info.skillRequirements().size());
        assertThrows(UnsupportedOperationException.class, () -> info.tags().add("x"));
        assertThrows(UnsupportedOperationException.class, () -> info.ownTags().clear());
        assertThrows(UnsupportedOperationException.class, () -> info.skillRequirements().clear());
    }

    @Test
    void severalTableTypes() {
        RecipeInfo info = new RecipeInfo("shaped/hoe", "Hoe", "farmer", Set.of(), Set.of(), List.of(), "SHAPED",
                List.of("farmer", "forester"));
        assertEquals("farmer", info.tableType());
        assertEquals(List.of("farmer", "forester"), info.tableTypes());
        assertTrue(info.allowsTable("Forester"), "ignores case");
        assertFalse(info.allowsTable("smith"));
        assertThrows(UnsupportedOperationException.class, () -> info.tableTypes().add("x"));
        assertThrows(IllegalArgumentException.class, () -> new RecipeInfo("a", "b", "smith", Set.of(), Set.of(), List.of(),
                "SHAPED", List.of("farmer")), "tableType must be the first entry");
    }

    @Test
    void oldConstructorsGiveOneTableType() {
        assertEquals(List.of("anvil"), new RecipeInfo("a", "b", "anvil").tableTypes());
        assertEquals(List.of("anvil"), new RecipeInfo("a", "b", "anvil", Set.of(), Set.of(), List.of(), "SHAPED").tableTypes());
        assertTrue(new RecipeInfo("a", "b", "ANY").allowsTable("anything"));
    }

    @Test
    void refusesNulls() {
        assertThrows(NullPointerException.class, () -> new RecipeInfo("a", "b", "c", null, Set.of(), List.of()));
        assertThrows(NullPointerException.class, () -> new SkillRequirementInfo(null, "novice"));
    }
}
