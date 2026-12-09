package org.skysongdev.skysongCrafting.api;

import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

/**
 * One entry of a {@code random} output as {@link CraftRollEvent} shows it.
 *
 * @param index      the entry's position in the output file's {@code output_items}, counted from 0
 * @param templateId the SkysongItems saved item the entry makes, such as {@code flax_waste}
 * @param baseChance the chance each roll picks this entry without modifiers: the file's {@code chances}
 *                   value divided by their total, so all entries add up to 1
 * @param outputTags the entry's output tags with every group above them; sorted and unmodifiable
 * @since 1.2.0
 */
public record RollEntry(int index, String templateId, double baseChance, Set<String> outputTags) {
    public RollEntry {
        Objects.requireNonNull(templateId, "templateId");
        outputTags = Collections.unmodifiableSortedSet(new TreeSet<>(Objects.requireNonNull(outputTags, "outputTags")));
    }
}
