package org.skysongdev.skysongCrafting.data.output.utils;

import org.skysongdev.skysongitems.api.LoreSection;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Reads and writes one section of the description SkysongItems stores in an item's {@code lore} tag.
 * <p>
 * SkysongItems keeps the physical, functional and skill descriptions (the ones staff edit with
 * {@code /si physdesc}, {@code /si funcdesc} and {@code /si skilldesc}) in that one string tag, in
 * that order, joined by {@value #SEPARATOR}. Its public API offers no way to reach one section, so
 * this follows that storage format. A section the text doesn't reach reads as empty.
 */
public final class DescriptionSections {
    /** What SkysongItems puts between the sections of the stored {@code lore} tag. */
    public static final String SEPARATOR = "§";

    /** The SkysongItems tag that stores the description. */
    public static final String LORE_TAG = "lore";

    private DescriptionSections() {}

    /** The section a written name stands for ({@code physical}, {@code functional}, {@code skill}), ignoring case. */
    public static Optional<LoreSection> parse(String name) {
        if (name == null) return Optional.empty();
        String upper = name.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(LoreSection.values()).filter(section -> section.name().equals(upper)).findFirst();
    }

    /** The written names of the sections, for messages. */
    public static String names() {
        return "physical, functional or skill";
    }

    /** One section of the stored text; empty when the text is null or doesn't reach it. */
    public static String read(String stored, LoreSection section) {
        List<String> sections = split(stored);
        return section.ordinal() < sections.size() ? sections.get(section.ordinal()) : "";
    }

    /** The stored text with one section replaced, the other sections as they were. */
    public static String write(String stored, LoreSection section, String text) {
        if (text.contains(SEPARATOR)) {
            throw new IllegalArgumentException("a description section can't contain '" + SEPARATOR + "'");
        }
        List<String> sections = split(stored);
        while (sections.size() < LoreSection.values().length) {
            sections.add("");
        }
        sections.set(section.ordinal(), text);
        return String.join(SEPARATOR, sections);
    }

    private static List<String> split(String stored) {
        if (stored == null || stored.isEmpty()) return new ArrayList<>();
        // -1 keeps empty sections at the end, so a later section never shifts.
        return new ArrayList<>(Arrays.asList(stored.split(SEPARATOR, -1)));
    }
}
