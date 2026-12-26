package org.skysongdev.skysongCrafting.data.recipe;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.skysongdev.skysongCrafting.data.menus.ItemSpec;

import java.io.StringReader;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Recipe icons as files write them. No ItemStacks or server. */
class RecipeIconTest {
    private static ItemSpec parse(String yaml) {
        return RecipeIcon.parse(YamlConfiguration.loadConfiguration(new StringReader(yaml)),
                Set.of("BOWL", "PAPER", "RED_WOOL")::contains);
    }

    @Test
    void materialNameStillWorks() {
        ItemSpec icon = parse("icon: bowl\n");
        assertEquals("BOWL", icon.material());
        assertNull(icon.itemModel());
        assertFalse(icon.hasCustomModelData());
    }

    @Test
    void missingIconIsRedWool() {
        assertEquals("RED_WOOL", parse("name: x\n").material());
    }

    @Test
    void mapTakesModelAndCustomModelData() {
        ItemSpec icon = parse("""
                icon:
                  material: PAPER
                  item_model: "skysong:stew"
                  custom_model_data: { floats: [3], strings: ["stew"], flags: [true], colors: ["#FF0000"] }
                """);
        assertEquals("PAPER", icon.material());
        assertEquals("skysong:stew", icon.itemModel());
        assertEquals(List.of(3f), icon.cmdFloats());
        assertEquals(List.of("stew"), icon.cmdStrings());
        assertEquals(List.of(true), icon.cmdFlags());
        assertEquals(List.of(0xFF0000), icon.cmdColors());
    }

    @Test
    void nameAndLoreInTheMapAreNotUsed() {
        ItemSpec icon = parse("icon: { material: PAPER, name: \"<red>x\", lore: [a] }\n");
        assertNull(icon.name());
        assertTrue(icon.lore().isEmpty());
    }

    @Test
    void badIconsAreRefused() {
        assertThrows(IllegalArgumentException.class, () -> parse("icon: NOT_A_THING\n"));
        assertThrows(IllegalArgumentException.class, () -> parse("icon: { item_model: \"skysong:x\" }\n"));
        assertThrows(IllegalArgumentException.class, () -> parse("icon: { material: PAPER, item_model: \"Bad Model\" }\n"));
        assertThrows(IllegalArgumentException.class, () -> parse("icon: [PAPER]\n"));
    }
}
