package org.skysongdev.skysongCrafting.utils;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Workstation type lookup by the id typed in /sc workbench create. Plain strings, no server. */
class FindIgnoringCaseTest {
    private static Map<String, String> types() {
        Map<String, String> map = new LinkedHashMap<>();
        map.put("test_station", "lower");
        map.put("Nursery_Bench", "mixed");
        return map;
    }

    @Test
    void idWithCapitalsIsFoundWhateverTheTypedCase() {
        assertEquals("mixed", Utils.findIgnoringCase(types(), "Nursery_Bench"));
        assertEquals("mixed", Utils.findIgnoringCase(types(), "nursery_bench"));
        assertEquals("mixed", Utils.findIgnoringCase(types(), "NURSERY_BENCH"));
    }

    @Test
    void lowerCaseIdStillWorks() {
        assertEquals("lower", Utils.findIgnoringCase(types(), "Test_Station"));
    }

    @Test
    void exactMatchWinsOverCaseInsensitiveOne() {
        Map<String, String> map = types();
        map.put("nursery_bench", "exact");
        assertEquals("exact", Utils.findIgnoringCase(map, "nursery_bench"));
        assertEquals("mixed", Utils.findIgnoringCase(map, "Nursery_Bench"));
    }

    @Test
    void unknownOrNullIsNull() {
        assertNull(Utils.findIgnoringCase(types(), "forge"));
        assertNull(Utils.findIgnoringCase(types(), null));
    }
}
