package org.skysongdev.skysongCrafting.data.output.utils;

import org.junit.jupiter.api.Test;
import org.skysongdev.skysongitems.api.LoreSection;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

/** Covers reading and replacing one section of the description SkysongItems stores in the lore tag. */
class DescriptionSectionsTest {
    private static final String STORED = "&7A wooden shield§&aBlocks arrows§&bShieldwork";

    @Test
    void eachSectionIsRead() {
        assertEquals("&7A wooden shield", DescriptionSections.read(STORED, LoreSection.PHYSICAL));
        assertEquals("&aBlocks arrows", DescriptionSections.read(STORED, LoreSection.FUNCTIONAL));
        assertEquals("&bShieldwork", DescriptionSections.read(STORED, LoreSection.SKILL));
    }

    @Test
    void aSectionTheTextDoesNotReachReadsEmpty() {
        assertEquals("", DescriptionSections.read("only physical", LoreSection.SKILL));
        assertEquals("", DescriptionSections.read(null, LoreSection.PHYSICAL));
        assertEquals("", DescriptionSections.read("", LoreSection.FUNCTIONAL));
    }

    @Test
    void writingOneSectionKeepsTheOthers() {
        assertEquals("&7Painted oak§&aBlocks arrows§&bShieldwork",
                DescriptionSections.write(STORED, LoreSection.PHYSICAL, "&7Painted oak"));
        assertEquals("&7A wooden shield§&aBlocks arrows§",
                DescriptionSections.write(STORED, LoreSection.SKILL, ""));
    }

    @Test
    void emptySectionsAtTheEndStayInPlace() {
        String stored = DescriptionSections.write("phys§§", LoreSection.FUNCTIONAL, "func");
        assertEquals("phys§func§", stored);
        assertEquals("", DescriptionSections.read("phys§func§", LoreSection.SKILL));
    }

    @Test
    void writingToAnItemWithoutDescriptionFillsTheRest() {
        assertEquals("§§skill", DescriptionSections.write(null, LoreSection.SKILL, "skill"));
    }

    @Test
    void textWithTheSeparatorIsRefused() {
        assertThrows(IllegalArgumentException.class,
                () -> DescriptionSections.write(STORED, LoreSection.PHYSICAL, "a§b"));
    }

    @Test
    void sectionNamesIgnoreCase() {
        assertEquals(Optional.of(LoreSection.PHYSICAL), DescriptionSections.parse(" Physical "));
        assertEquals(Optional.of(LoreSection.SKILL), DescriptionSections.parse("skill"));
        assertEquals(Optional.empty(), DescriptionSections.parse("lore"));
    }
}
