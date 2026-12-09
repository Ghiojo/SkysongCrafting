package org.skysongdev.skysongCrafting.utils;

import org.skysongdev.skysongCrafting.data.item.TemplateItem;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the per-entry lists of an output file ({@code output_items} and the lists parallel to it).
 * Knows nothing about Bukkit, so it is unit-tested.
 */
public final class OutputEntryParser {
    private static final Pattern AMOUNT_SUFFIX = Pattern.compile("([\\*])([0-9]+)");

    private OutputEntryParser() {
    }

    /**
     * Reads {@code output_items}: SkysongItems saved item ids, optionally with {@code *N}. An entry whose
     * saved item doesn't exist is warned about and skipped; the entries after it keep their file index.
     *
     * @param fileName   the output file's name, for warnings
     * @param savedItems the ids SkysongItems has saved items for
     */
    public static List<TemplateItem> entries(List<String> outputItems, Set<String> savedItems, String fileName, Consumer<String> warn) {
        List<TemplateItem> entries = new ArrayList<>();
        for (int index = 0; index < outputItems.size(); index++) {
            String entry = outputItems.get(index);
            if (entry == null || entry.isEmpty()) continue;
            String itemID = entry;
            int number = 1;
            Matcher matcher = AMOUNT_SUFFIX.matcher(itemID);
            if (matcher.find()) {
                number = Integer.parseInt(matcher.group(2));
                itemID = itemID.replace(matcher.group(0), "");
            }
            itemID = itemID.trim();
            if (!savedItems.contains(itemID)) {
                warn.accept("Output " + fileName + ": SkysongItems has no saved item named '" + itemID
                        + "' (save it with /si saveitem). Item skipped.");
                continue;
            }
            entries.add(new TemplateItem(itemID, number, index));
        }
        return entries;
    }

    /**
     * Picks each loaded entry's chance from {@code chances}, which runs parallel to {@code output_items} as
     * written. Returns {@code null} (after a warning) when the lengths differ, so the output is refused.
     *
     * @param fileEntries how many entries {@code output_items} has in the file
     */
    public static List<Float> alignedChances(List<Float> chances, int fileEntries, List<TemplateItem> entries,
                                             String fileName, Consumer<String> warn) {
        if (chances.size() != fileEntries) {
            warn.accept("Output " + fileName + ": 'chances' has " + chances.size() + " entries but 'output_items' has "
                    + fileEntries + "; they must match one to one. Output not loaded.");
            return null;
        }
        List<Float> aligned = new ArrayList<>();
        for (TemplateItem entry : entries) aligned.add(chances.get(entry.entryIndex()));
        return aligned;
    }
}
