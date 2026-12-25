package org.skysongdev.skysongCrafting.data.output.steps;

import org.bukkit.Color;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.output.OutputException;
import org.skysongdev.skysongCrafting.data.output.steps.CMDStep.CmdType;
import org.skysongdev.skysongCrafting.data.output.steps.CMDStep.Operation;
import org.skysongdev.skysongCrafting.data.output.utils.PlaceholderParser;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Covers how the composite {@code cmd} step edits a custom model data list. The list logic is
 * tested on plain lists: an item with no custom model data hands the step an empty list, so
 * {@code new ArrayList<>()} stands for that item without creating a server-backed ItemStack.
 */
class CMDStepTest {

    private static final Float F0 = CMDStep.padValue(CmdType.FLOAT, Float.class);
    private static final String S0 = CMDStep.padValue(CmdType.STRING, String.class);
    private static final Boolean B0 = CMDStep.padValue(CmdType.BOOLEAN, Boolean.class);
    private static final Color C0 = CMDStep.padValue(CmdType.COLOR, Color.class);

    @Test
    void padValuesMatchSkysongItemsCmdSet() {
        assertEquals(0f, F0);
        assertEquals("", S0);
        assertEquals(false, B0);
        assertEquals(Color.fromRGB(0, 0, 0), C0);
    }

    // --- item with no custom model data (empty list) ---

    @Test
    void setOnItemWithoutCmdCreatesAndPadsTheList() throws OutputException {
        List<String> strings = new ArrayList<>();
        CMDStep.edit(strings, Operation.SET, 2, S0, () -> "foo");
        assertEquals(List.of("", "", "foo"), strings);
    }

    @Test
    void setAtIndexZeroOnItemWithoutCmd() throws OutputException {
        List<Float> floats = new ArrayList<>();
        CMDStep.edit(floats, Operation.SET, 0, F0, () -> 3f);
        assertEquals(List.of(3f), floats);
    }

    @Test
    void addAtIndexOnItemWithoutCmdPadsBeforeIt() throws OutputException {
        List<Boolean> flags = new ArrayList<>();
        CMDStep.edit(flags, Operation.ADD, 3, B0, () -> true);
        assertEquals(List.of(false, false, false, true), flags);
    }

    @Test
    void addWithoutIndexOnItemWithoutCmdAppends() throws OutputException {
        List<Color> colors = new ArrayList<>();
        CMDStep.edit(colors, Operation.ADD, null, C0, () -> Color.RED);
        assertEquals(List.of(Color.RED), colors);
    }

    @Test
    void removeOnItemWithoutCmdLeavesItEmpty() throws OutputException {
        List<Float> floats = new ArrayList<>();
        CMDStep.edit(floats, Operation.REMOVE, 2, F0, () -> fail("remove needs no value"));
        assertEquals(List.of(), floats);
    }

    // --- item whose list is shorter than the index ---

    @Test
    void setPastTheEndPadsAndKeepsExistingEntries() throws OutputException {
        List<Color> colors = new ArrayList<>(List.of(Color.RED));
        CMDStep.edit(colors, Operation.SET, 3, C0, () -> Color.BLUE);
        assertEquals(List.of(Color.RED, C0, C0, Color.BLUE), colors);
    }

    @Test
    void addPastTheEndPadsAndKeepsExistingEntries() throws OutputException {
        List<Float> floats = new ArrayList<>(List.of(1f, 2f));
        CMDStep.edit(floats, Operation.ADD, 3, F0, () -> 5f);
        assertEquals(List.of(1f, 2f, 0f, 5f), floats);
    }

    @Test
    void addRightAtTheEndNeedsNoPadding() throws OutputException {
        List<String> strings = new ArrayList<>(List.of("a", "b"));
        CMDStep.edit(strings, Operation.ADD, 2, S0, () -> "c");
        assertEquals(List.of("a", "b", "c"), strings);
    }

    @Test
    void removePastTheEndChangesNothing() throws OutputException {
        List<String> strings = new ArrayList<>(List.of("a", "b"));
        CMDStep.edit(strings, Operation.REMOVE, 5, S0, () -> fail("remove needs no value"));
        assertEquals(List.of("a", "b"), strings);
    }

    // --- in-range behaviour is unchanged ---

    @Test
    void inRangeOperationsWorkAsBefore() throws OutputException {
        List<String> strings = new ArrayList<>(List.of("a", "b", "c"));
        CMDStep.edit(strings, Operation.SET, 1, S0, () -> "B");
        assertEquals(List.of("a", "B", "c"), strings);
        CMDStep.edit(strings, Operation.ADD, 0, S0, () -> "z");
        assertEquals(List.of("z", "a", "B", "c"), strings);
        CMDStep.edit(strings, Operation.REMOVE, 2, S0, () -> fail("remove needs no value"));
        assertEquals(List.of("z", "a", "c"), strings);
    }

    // --- errors ---

    @Test
    void negativeIndexRefusesTheCraft() {
        for (Operation op : Operation.values()) {
            List<String> strings = new ArrayList<>(List.of("a"));
            OutputException e = assertThrows(OutputException.class, () -> CMDStep.edit(strings, op, -1, S0, () -> "x"));
            assertTrue(e.getMessage().contains("negative"), e.getMessage());
            assertEquals(List.of("a"), strings, "list must be untouched when the craft is refused");
        }
    }

    @Test
    void setAndRemoveStillNeedAnIndex() {
        assertThrows(OutputException.class, () -> CMDStep.edit(new ArrayList<String>(), Operation.SET, null, S0, () -> "x"));
        assertThrows(OutputException.class, () -> CMDStep.edit(new ArrayList<String>(), Operation.REMOVE, null, S0, () -> "x"));
    }

    @Test
    void failingValueLeavesListUnpadded() {
        List<String> strings = new ArrayList<>();
        assertThrows(OutputException.class, () -> CMDStep.edit(strings, Operation.SET, 3, S0, () -> {
            throw new OutputException("bad value");
        }));
        assertEquals(List.of(), strings);
    }

    // --- array tags spread into consecutive entries ---

    private static CMDStep.Entry array(String source, String... values) {
        return new CMDStep.Entry(source, new PlaceholderParser.Resolved(List.of(values), true));
    }

    private static CMDStep.Entry single(String value) {
        return new CMDStep.Entry(value, new PlaceholderParser.Resolved(List.of(value), false));
    }

    private static final CMDStep.Converter<String> AS_TEXT = (v, src) -> v;
    private static final CMDStep.Converter<Float> AS_FLOAT = (v, src) -> PlaceholderParser.toFloat(v, src, "float value");

    @Test
    void stringArraySpreadsIntoEveryEntry() throws OutputException {
        List<String> out = CMDStep.combine(List.of(array("marked:0;tag:effects", "regen", "haste", "luck")), AS_TEXT, false);
        assertEquals(List.of("regen", "haste", "luck"), out);
    }

    @Test
    void arraysAndSingleValuesAreWrittenInOrder() throws OutputException {
        List<String> out = CMDStep.combine(List.of(
                single("spruce"),
                array("marked:0;tag:effects", "regen", "haste"),
                array("marked:1;tag:effects", "luck")), AS_TEXT, false);
        assertEquals(List.of("spruce", "regen", "haste", "luck"), out);
    }

    @Test
    void floatArraysAreNotSummed() throws OutputException {
        List<Float> out = CMDStep.combine(List.of(array("pivot;tag:weights", "1", "2.5"), single("3")), AS_FLOAT, true);
        assertEquals(List.of(1f, 2.5f, 3f), out);
    }

    @Test
    void withoutArraysFloatsStillSumAndOthersTakeTheFirst() throws OutputException {
        assertEquals(List.of(4.5f), CMDStep.combine(List.of(single("1.5"), single("3")), AS_FLOAT, true));
        assertEquals(List.of("a"), CMDStep.combine(List.of(single("a"), single("b")), AS_TEXT, false));
    }

    @Test
    void emptyArrayWritesNothing() throws OutputException {
        assertEquals(List.of(), CMDStep.combine(List.of(array("marked:0;tag:effects")), AS_TEXT, false));
        List<String> strings = new ArrayList<>(List.of("a"));
        CMDStep.editAll(strings, Operation.SET, 3, S0, List::of);
        CMDStep.editAll(strings, Operation.ADD, 0, S0, List::of);
        CMDStep.editAll(strings, Operation.ADD, null, S0, List::of);
        assertEquals(List.of("a"), strings);
    }

    @Test
    void arrayElementThatIsNotANumberRefusesTheCraft() {
        assertThrows(OutputException.class,
                () -> CMDStep.combine(List.of(array("pivot;tag:names", "1", "oak")), AS_FLOAT, true));
    }

    @Test
    void setManyOverwritesFromIndexAndGrowsTheList() throws OutputException {
        List<String> strings = new ArrayList<>(List.of("a", "b", "c"));
        CMDStep.editAll(strings, Operation.SET, 1, S0, () -> List.of("x", "y", "z"));
        assertEquals(List.of("a", "x", "y", "z"), strings);
    }

    @Test
    void setManyPastTheEndPadsFirst() throws OutputException {
        List<String> strings = new ArrayList<>();
        CMDStep.editAll(strings, Operation.SET, 2, S0, () -> List.of("x", "y"));
        assertEquals(List.of("", "", "x", "y"), strings);
    }

    @Test
    void addManyInsertsInOrderAtIndex() throws OutputException {
        List<Boolean> flags = new ArrayList<>(List.of(true, true));
        CMDStep.editAll(flags, Operation.ADD, 1, B0, () -> List.of(false, false));
        assertEquals(List.of(true, false, false, true), flags);
    }

    @Test
    void addManyWithoutIndexAppends() throws OutputException {
        List<Float> floats = new ArrayList<>(List.of(1f));
        CMDStep.editAll(floats, Operation.ADD, null, F0, () -> List.of(2f, 3f));
        assertEquals(List.of(1f, 2f, 3f), floats);
    }

    @Test
    void setManyStillNeedsAnIndex() {
        assertThrows(OutputException.class,
                () -> CMDStep.editAll(new ArrayList<String>(), Operation.SET, null, S0, () -> List.of("x")));
    }
}
