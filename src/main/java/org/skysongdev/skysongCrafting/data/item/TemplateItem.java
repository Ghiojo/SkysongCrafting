package org.skysongdev.skysongCrafting.data.item;

/**
 * One entry of an output file's {@code output_items}: a SkysongItems saved item (the id
 * {@code /si loaditem} takes, such as {@code sword} or {@code weapons/sword}) and how many
 * of it a craft gives. The item itself is created fresh on every craft.
 *
 * @param entryIndex the entry's position in {@code output_items} as written in the file, counted from 0.
 *                   Entries that were skipped at load (a missing saved item) keep their place, so the
 *                   index always matches the file and the lists that run parallel to it ({@code chances}).
 */
public record TemplateItem(String templateId, int amount, int entryIndex) {
}
