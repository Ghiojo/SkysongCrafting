package org.skysongdev.skysongCrafting.data.tags;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Resolves ingredient tags ({@code tags/} files) that list other tags: an {@code items} entry written
 * {@code #other_tag} stands for every item of that tag, followed through tags of tags.
 * <pre>
 *   tag_id: "cooking_ingredients"
 *   items: ["#unskilled_ingredients", "#novice_ingredients", "salt"]
 * </pre>
 * Items keep their first position and each appears once. A loop (a tag that ends up inside itself) is
 * warned about, naming the loop, and the entry that closes it is dropped. An entry naming a tag that doesn't
 * exist is warned about and dropped. Pure, so it can be tested without a server.
 */
public final class IngredientTags {
    private IngredientTags() {}

    /**
     * @param raw tag id to its {@code items} as written
     * @return tag id to its crafting ids, with every {@code #tag} entry replaced by that tag's items
     */
    public static Map<String, ArrayList<String>> resolve(Map<String, ? extends List<String>> raw, Consumer<String> warnings) {
        Map<String, ArrayList<String>> resolved = new LinkedHashMap<>();
        for (String tag : raw.keySet()) {
            resolved.put(tag, new ArrayList<>(expand(tag, raw, new ArrayList<>(), warnings)));
        }
        return resolved;
    }

    private static Set<String> expand(String tag, Map<String, ? extends List<String>> raw, List<String> path, Consumer<String> warnings) {
        Set<String> items = new LinkedHashSet<>();
        path.add(tag);
        for (String entry : raw.get(tag)) {
            String trimmed = entry == null ? "" : entry.trim();
            if (trimmed.isEmpty()) continue;
            if (!trimmed.startsWith("#")) {
                items.add(trimmed);
                continue;
            }
            String inner = trimmed.substring(1);
            int loopStart = path.indexOf(inner);
            if (loopStart >= 0) {
                List<String> loop = new ArrayList<>(path.subList(loopStart, path.size()));
                loop.add(inner);
                warnings.accept("Ingredient tag loop " + String.join(" -> ", loop) + ". Cut: '#" + inner + "' in tag '" + tag + "' is ignored.");
                continue;
            }
            if (!raw.containsKey(inner)) {
                warnings.accept("Ingredient tag '" + tag + "' lists '#" + inner + "', but there is no such tag. That entry is ignored.");
                continue;
            }
            items.addAll(expand(inner, raw, path, warnings));
        }
        path.remove(path.size() - 1);
        return items;
    }
}
