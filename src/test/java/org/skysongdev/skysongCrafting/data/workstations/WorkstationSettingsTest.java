package org.skysongdev.skysongCrafting.data.workstations;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.GUI.WorkbenchGUIType;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

/** workstations.yml icon and gui_layout checks. No ItemStacks or server. */
class WorkstationSettingsTest {
    private static final Predicate<String> ITEMS = Set.of("CRAFTING_TABLE", "OAK_SAPLING", "FURNACE")::contains;
    private final List<String> warnings = new ArrayList<>();

    @Test
    void validIconIsUpperCased() {
        assertEquals("OAK_SAPLING", WorkstationSettings.icon("nursery", " oak_sapling ", ITEMS, warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void unknownIconFallsBackWithWarning() {
        assertEquals("CRAFTING_TABLE", WorkstationSettings.icon("nursery", "SAPLING", ITEMS, warnings::add));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("nursery") && warnings.get(0).contains("SAPLING"));
    }

    @Test
    void missingIconFallsBackWithWarning() {
        assertEquals("CRAFTING_TABLE", WorkstationSettings.icon("nursery", null, ITEMS, warnings::add));
        assertEquals("CRAFTING_TABLE", WorkstationSettings.icon("nursery", "  ", ITEMS, warnings::add));
        assertEquals(2, warnings.size());
    }

    @Test
    void layoutIsCaseInsensitiveAndDefaultsToWorkbench() {
        assertEquals(WorkbenchGUIType.SMELTER, WorkstationSettings.layout("forge", "smelter", warnings::add));
        assertEquals(WorkbenchGUIType.WORKBENCH, WorkstationSettings.layout("forge", null, warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void unknownLayoutFallsBackWithWarning() {
        assertEquals(WorkbenchGUIType.WORKBENCH, WorkstationSettings.layout("forge", "SMELTR", warnings::add));
        assertEquals(1, warnings.size());
        assertTrue(warnings.get(0).contains("SMELTR"));
    }
}
