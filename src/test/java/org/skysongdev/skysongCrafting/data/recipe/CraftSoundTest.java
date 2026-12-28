package org.skysongdev.skysongCrafting.data.recipe;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftSoundTest {

    @Test
    void missingSoundUsesTheDefaultKey() {
        assertEquals("entity.villager.work_toolsmith", CraftSound.key(null));
    }

    @Test
    void keysAreLowercasedAndLoseTheMinecraftPrefix() {
        assertEquals("block.anvil.use", CraftSound.key(" Minecraft:Block.Anvil.Use "));
    }

    @Test
    void noneAndBlankAreSilent() {
        assertEquals("", CraftSound.key("none"));
        assertEquals("", CraftSound.key(""));
    }

    @Test
    void enumStyleNamesGetAHint() {
        assertTrue(CraftSound.unknownWarning("Recipe a.yml", "block_anvil_use").contains("dots"));
        assertFalse(CraftSound.unknownWarning("Recipe a.yml", "block.anvil.usee").contains("dots"));
    }
}
