package org.skysongdev.skysongCrafting.data.output.steps;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.output.OutputException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ArrayWriteTest {
    @Test
    void setAndAddKeepOrderAndRepeatsUnlessDistinct() throws OutputException {
        assertEquals(List.of("regen", "haste", "regen"), ArrayWrite.combine(List.of(), List.of("regen", "haste", "regen"), false, "effects"));
        assertEquals(List.of("regen", "haste"), ArrayWrite.combine(List.of(), List.of("regen", "haste", "regen"), true, "effects"));
        assertEquals(List.of("luck", "regen", "haste"), ArrayWrite.combine(List.of("luck", "regen"), List.of("regen", "haste"), true, "effects"));
        assertEquals(List.of(1, 2, 2), ArrayWrite.combine(List.of(1), List.of(2, 2), false, "levels"));
    }

    @Test
    void moreThan64ValuesAreRefused() throws OutputException {
        List<String> sixtyFour = new ArrayList<>(Collections.nCopies(64, "x"));
        assertEquals(64, ArrayWrite.combine(List.of(), sixtyFour, false, "effects").size());
        OutputException e = assertThrows(OutputException.class, () -> ArrayWrite.combine(List.of("y"), sixtyFour, false, "effects"));
        assertTrue(e.getMessage().contains("65"), e.getMessage());
        assertEquals(2, ArrayWrite.combine(List.of("y"), sixtyFour, true, "effects").size(), "distinct drops the repeats first");
    }

    @Test
    void removeTakesOutEveryCopy() {
        assertEquals(List.of("haste"), ArrayWrite.without(List.of("regen", "haste", "regen"), List.of("regen", "luck")));
    }
}
