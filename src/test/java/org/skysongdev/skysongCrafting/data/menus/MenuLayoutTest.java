package org.skysongdev.skysongCrafting.data.menus;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class MenuLayoutTest {
    private static final Predicate<String> MATERIALS = Set.of("BARRIER", "ARROW", "PAPER", "RED_STAINED_GLASS_PANE", "LIME_STAINED_GLASS_PANE",
            "GRAY_STAINED_GLASS_PANE", "STICK")::contains;
    private final List<String> warnings = new ArrayList<>();

    private MenuLayout parse(String yaml) {
        return MenuLayoutParser.parse("test", YamlConfiguration.loadConfiguration(new StringReader(yaml)), MATERIALS, warnings::add);
    }

    @Test
    void slotListsReadRangesAndSingles() {
        assertEquals(List.of(12, 13, 14, 21, 7), SlotList.parse("12-14, 21,7", 54));
        assertThrows(IllegalArgumentException.class, () -> SlotList.parse("12-14,13", 54), "listed twice");
        assertThrows(IllegalArgumentException.class, () -> SlotList.parse("50-54", 54), "outside");
        assertThrows(IllegalArgumentException.class, () -> SlotList.parse("5-2", 54), "backwards");
        assertThrows(IllegalArgumentException.class, () -> SlotList.parse("a-b", 54));
        assertThrows(IllegalArgumentException.class, () -> SlotList.parse(" ", 54));
    }

    @Test
    void pagingMaths() {
        Paging p = Paging.of(45, 20, 2);
        assertEquals(3, p.pages());
        assertEquals(20, p.first());
        assertEquals(40, p.end());
        assertTrue(p.hasPrevious());
        assertTrue(p.hasNext());
        Paging last = Paging.of(45, 20, 9);
        assertEquals(3, last.page(), "clamped to the last page");
        assertEquals(45, last.end());
        assertFalse(last.hasNext());
        Paging empty = Paging.of(0, 20, 1);
        assertEquals(1, empty.pages());
        assertFalse(empty.hasPrevious());
        assertFalse(empty.hasNext());
        assertEquals(0, empty.end());
        assertEquals(1, Paging.of(20, 20, 1).pages());
        assertEquals(2, Paging.of(21, 20, 1).pages());
    }

    @Test
    void theDefaultFileLoads() throws IOException {
        try (Reader reader = new InputStreamReader(getClass().getResourceAsStream("/menus/variant_default.yml"), StandardCharsets.UTF_8)) {
            MenuLayout menu = MenuLayoutParser.parse("variant_default", YamlConfiguration.loadConfiguration(reader), MATERIALS, warnings::add);
            assertNotNull(menu, warnings::toString);
            assertTrue(warnings.isEmpty(), warnings::toString);
            assertEquals(54, menu.size());
            assertEquals(10, menu.inputSlot());
            assertEquals(20, menu.contentSlots().size());
            assertEquals(45, menu.button("back").slot());
            assertEquals(49, menu.button("previous").slot());
            assertEquals(50, menu.button("page").slot());
            assertEquals(51, menu.button("next").slot());
            assertEquals(-1, menu.button("nothing").slot());
            assertEquals("<gray>Page {page} / {pages}", menu.button("page").item().name());
            assertTrue(menu.states().currentGlint());
            assertNull(menu.states().lockedIcon());
            assertEquals("<green>Current look", menu.lore("current"));
            assertNotNull(menu.filler());
            assertEquals("Pick a colour", menu.dialog("title"));
            assertEquals(MenuLayoutParser.DEFAULT_DIALOG.keySet(), menu.colorDialog().keySet());
            assertEquals(27, menu.dyeMenu().size());
            assertEquals(11, menu.dyeMenu().dyeSlot());
            assertEquals(13, menu.dyeMenu().previewSlot());
            assertEquals(15, menu.dyeMenu().buttons().get("accept").slot());
            assertEquals(18, menu.dyeMenu().buttons().get("back").slot());
        }
    }

    @Test
    void leftOutButtonsAndLinesUseTheDefaults() {
        MenuLayout menu = parse("""
                input_slot: 10
                content_slots: "12-16"
                option_lore:
                  click: ""
                buttons:
                  next:
                    slot: 53
                    material: stick
                    item_model: "skysong:arrow_right"
                    custom_model_data: { floats: [1.5], strings: ["next"], flags: [true], colors: ["#FF0000", "0,255,0"] }
                """);
        assertNotNull(menu, warnings::toString);
        assertEquals(53, menu.button("next").slot());
        ItemSpec next = menu.button("next").item();
        assertEquals("STICK", next.material());
        assertEquals("skysong:arrow_right", next.itemModel());
        assertEquals(List.of(1.5f), next.cmdFloats());
        assertEquals(List.of("next"), next.cmdStrings());
        assertEquals(List.of(true), next.cmdFlags());
        assertEquals(List.of(0xFF0000, 0x00FF00), next.cmdColors());
        assertEquals(49, menu.button("previous").slot());
        assertEquals("", menu.lore("click"));
        assertEquals("<red>Missing materials", menu.lore("missing_cost"));
        assertNull(menu.filler());
    }

    @Test
    void brokenMenusAreNotLoaded() {
        assertNull(parse("content_slots: \"12-16\"\n"), "no input slot");
        assertNull(parse("input_slot: 10\n"), "no content slots");
        assertNull(parse("rows: 7\ninput_slot: 10\ncontent_slots: \"12\"\n"), "rows");
        assertNull(parse("input_slot: 12\ncontent_slots: \"12-16\"\n"), "input inside content");
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\nbuttons:\n  page: { slot: 49, material: PAPER }\n"), "page on previous' slot");
        assertNull(parse("rows: 3\ninput_slot: 10\ncontent_slots: \"12-16\"\n"), "default button slots don't fit 3 rows");
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\nbuttons:\n  back: { material: DIAMOND_HOE }\n"), "unknown material");
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\nbuttons:\n  back: { material: BARRIER, item_model: \"Bad Model\" }\n"), "bad model");
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\nbuttons:\n  back: { material: BARRIER, custom_model_data: { colors: [\"#12\"] } }\n"), "bad colour");
        assertEquals(9, warnings.size(), warnings::toString);
        assertTrue(warnings.stream().allMatch(w -> w.startsWith("Menu menus/test: ") && w.endsWith("not loaded.")), warnings::toString);
    }

    @Test
    void dyeMenuSlotsAreChecked() {
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\ndye_menu: { dye_slot: 13 }\n"), "dye on the preview slot");
        assertNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\ndye_menu: { rows: 1 }\n"), "default slots don't fit one row");
        MenuLayout menu = parse("input_slot: 10\ncontent_slots: \"12-16\"\ndye_menu: { rows: 1, dye_slot: 0, preview_slot: 4, buttons: { accept: { slot: 8, material: ARROW }, back: { slot: 7, material: BARRIER } } }\ncolor_dialog: { title: \"Dye it\" }\n");
        assertNotNull(menu, warnings::toString);
        assertEquals(9, menu.dyeMenu().size());
        assertEquals("Dye it", menu.dialog("title"));
        assertEquals("Preview", menu.dialog("preview_button"));
    }

    @Test
    void unknownKeysAreWarnedAndIgnored() {
        assertNotNull(parse("input_slot: 10\ncontent_slots: \"12-16\"\nbuttons:\n  close: { material: BARRIER }\noption_lore:\n  sold_out: x\n"));
        assertEquals(2, warnings.size(), warnings::toString);
    }
}
