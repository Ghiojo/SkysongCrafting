package org.skysongdev.skysongCrafting.data.variants;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** What a variant station shows for one item (pure, so it can be tested). */
public final class VariantMenu {
    private VariantMenu() {}

    /** An option with the set and category it came from. */
    public record Entry(String setId, String categoryId, boolean showLocked, VariantOption option) {}

    /** A category as the menu shows it: every set's category of that id merged, named after the first. */
    public record Category(String id, String name, String icon, List<Entry> entries) {
        public Category {
            entries = List.copyOf(entries);
        }
    }

    /**
     * Merges the categories of the sets that apply to the item, by id, in the order the station offers its sets;
     * options keep their file order, each set's after the one before. Categories without options are left out.
     */
    public static List<Category> categories(List<VariantSet> applicable) {
        Map<String, String[]> heads = new LinkedHashMap<>();
        Map<String, List<Entry>> entries = new LinkedHashMap<>();
        for (VariantSet set : applicable) {
            for (VariantCategory category : set.categories()) {
                heads.putIfAbsent(category.id(), new String[]{category.name(), category.icon()});
                List<Entry> list = entries.computeIfAbsent(category.id(), k -> new ArrayList<>());
                for (VariantOption option : category.options()) {
                    list.add(new Entry(set.id(), category.id(), category.showLocked(), option));
                }
            }
        }
        List<Category> merged = new ArrayList<>();
        for (Map.Entry<String, List<Entry>> e : entries.entrySet()) {
            if (e.getValue().isEmpty()) continue;
            String[] head = heads.get(e.getKey());
            merged.add(new Category(e.getKey(), head[0], head[1], e.getValue()));
        }
        return merged;
    }

    /** Parses {@code current_when}: {@code REF;DATA OP VALUE}, such as {@code pivot;cmd:string:0 == rustic}. */
    public static String[] splitCondition(String written) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*([^;]+);(.+?)\\s*(==|!=|<=|>=|<|>)\\s*(.*?)\\s*$").matcher(written == null ? "" : written);
        if (!m.matches() || m.group(4).isEmpty()) {
            throw new IllegalArgumentException("'current_when' must read REFERENCE;DATA OPERATOR VALUE, such as \"pivot;cmd:string:0 == rustic\", got '" + written + "'");
        }
        String reference = m.group(1).trim().toLowerCase(java.util.Locale.ROOT);
        if (!reference.equals("pivot") && !reference.equals("marked:0")) {
            throw new IllegalArgumentException("'current_when' reads the item itself, so its reference must be pivot (or marked:0), got '" + m.group(1).trim() + "'");
        }
        return new String[]{m.group(2).trim(), m.group(3), m.group(4)};
    }
}
