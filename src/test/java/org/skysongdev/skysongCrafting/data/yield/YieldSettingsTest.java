package org.skysongdev.skysongCrafting.data.yield;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.output.OutputType;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** config.yml yield section and the recipe yield key. */
class YieldSettingsTest {
    private final List<String> warnings = new ArrayList<>();

    @Test
    void missingKeysUseDefaultsSilently() {
        assertEquals(YieldSettings.DEFAULT, YieldSettings.parse(null, null, null, warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void readsValidValues() {
        assertEquals(new YieldSettings(YieldRounding.NEAREST, 0, 2.5), YieldSettings.parse("nearest", 0, 2.5, warnings::add));
        assertEquals(new YieldSettings(YieldRounding.UP, 2, 3.0), YieldSettings.parse("UP", 2, 3, warnings::add));
        assertTrue(warnings.isEmpty());
    }

    @Test
    void badValuesWarnAndUseDefaults() {
        assertEquals(YieldSettings.DEFAULT, YieldSettings.parse("sideways", -1, 0, warnings::add));
        assertEquals(3, warnings.size(), warnings.toString());
        assertEquals(YieldSettings.DEFAULT, YieldSettings.parse("chance", "one", "lots", warnings::add));
        assertEquals(5, warnings.size());
    }

    @Test
    void recipeYieldKey() {
        assertFalse(YieldMode.parseLocked(null, OutputType.BASIC, "r.yml", warnings::add));
        assertFalse(YieldMode.parseLocked(null, OutputType.RANDOM, "r.yml", warnings::add));
        assertTrue(YieldMode.parseLocked(null, OutputType.RANDOM_ID, "r.yml", warnings::add));
        assertTrue(YieldMode.parseLocked(null, OutputType.COMPOSITE, "r.yml", warnings::add));
        assertTrue(YieldMode.parseLocked("locked", OutputType.BASIC, "r.yml", warnings::add));
        assertFalse(YieldMode.parseLocked("Open", OutputType.COMPOSITE, "r.yml", warnings::add));
        assertTrue(warnings.isEmpty());
        assertTrue(YieldMode.parseLocked("maybe", OutputType.RANDOM_ID, "r.yml", warnings::add));
        assertTrue(warnings.get(0).contains("r.yml") && warnings.get(0).contains("Using locked"), warnings.get(0));
    }
}
