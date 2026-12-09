package org.skysongdev.skysongCrafting.data.item;

import java.util.Objects;
import java.util.Set;

/**
 * One entry of an output file's {@code output_items}: a SkysongItems saved item (the id
 * {@code /si loaditem} takes, such as {@code sword} or {@code weapons/sword}) and how many
 * of it a craft gives. The item itself is created fresh on every craft.
 *
 * @param entryIndex the entry's position in {@code output_items} as written in the file, counted from 0.
 *                   Entries that were skipped at load (a missing saved item) keep their place, so the
 *                   index always matches the file and the lists that run parallel to it ({@code chances},
 *                   {@code output_tags}).
 * @param outputTags the entry's output tags from {@code output_tags}, expanded with every group above them;
 *                   sorted and unmodifiable, empty for none
 */
public record TemplateItem(String templateId, int amount, int entryIndex, Set<String> outputTags) {
    public TemplateItem {
        outputTags = java.util.Collections.unmodifiableSortedSet(new java.util.TreeSet<>(Objects.requireNonNull(outputTags, "outputTags")));
    }

    /** An entry without output tags. */
    public TemplateItem(String templateId, int amount, int entryIndex) {
        this(templateId, amount, entryIndex, Set.of());
    }

    /** @return this entry with these output tags instead */
    public TemplateItem withOutputTags(Set<String> tags) {
        return new TemplateItem(templateId, amount, entryIndex, tags);
    }
}
