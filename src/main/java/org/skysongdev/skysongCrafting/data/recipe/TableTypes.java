package org.skysongdev.skysongCrafting.data.recipe;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * The workstation types a recipe can be crafted on: its {@code table_type}, one workstations.yml key, a list of
 * keys, or {@code ANY}. Keys match ignoring case, so a recipe keeps working when a key is re-cased.
 */
public final class TableTypes {
    /** {@code table_type} that lets a recipe be crafted on every workstation. */
    public static final String ANY = "ANY";
    /** What a recipe without {@code table_type} gets: it matches no workstation. */
    public static final String NONE = "NONE";

    private TableTypes() {}

    /**
     * Reads {@code table_type} as written: a single string ({@code farmer}) or a list ({@code [farmer, forester]}).
     * Blank and duplicate entries are dropped (with a warning for blanks); {@code ANY} anywhere in a list makes the
     * whole list {@code [ANY]}. A missing or empty value gives {@code [NONE]}.
     *
     * @param value the raw YAML value of {@code table_type}, or {@code null}
     * @param where what to name in warnings, such as {@code Recipe stew.yml}
     * @param warn  where warnings go
     * @return the workstation types, in file order; never empty
     */
    public static List<String> parse(Object value, String where, Consumer<String> warn) {
        List<String> raw = new ArrayList<>();
        if (value instanceof Collection<?> list) {
            for (Object entry : list) raw.add(entry == null ? "" : String.valueOf(entry));
        } else if (value != null) {
            raw.add(String.valueOf(value));
        }
        List<String> types = new ArrayList<>();
        for (String entry : raw) {
            String type = entry.trim();
            if (type.isEmpty()) {
                warn.accept(where + ": table_type has an empty entry. Ignored.");
                continue;
            }
            if (ANY.equalsIgnoreCase(type)) return List.of(ANY);
            if (types.stream().noneMatch(type::equalsIgnoreCase)) types.add(type);
        }
        if (types.isEmpty()) {
            warn.accept(where + ": no table_type, so no workstation can craft it.");
            return List.of(NONE);
        }
        return List.copyOf(types);
    }

    /** Whether a recipe with these table types can be crafted on a workstation of this type (its workstations.yml key). */
    public static boolean allows(List<String> tableTypes, String workstationType) {
        for (String type : tableTypes) {
            if (ANY.equalsIgnoreCase(type)) return true;
            if (workstationType != null && type.equalsIgnoreCase(workstationType)) return true;
        }
        return false;
    }

    /**
     * The entries that name no loaded workstation, as written; {@code ANY} and {@code NONE} never count.
     *
     * @param loaded the workstations.yml keys that loaded
     */
    public static List<String> unknown(List<String> tableTypes, Collection<String> loaded) {
        List<String> missing = new ArrayList<>();
        for (String type : tableTypes) {
            if (ANY.equalsIgnoreCase(type) || NONE.equals(type)) continue;
            if (loaded.stream().noneMatch(type::equalsIgnoreCase)) missing.add(type);
        }
        return missing;
    }

    /** The table types as {@link org.skysongdev.skysongCrafting.api.RecipeInfo#tableType()} reports one: the first. */
    public static String first(List<String> tableTypes) {
        return tableTypes.isEmpty() ? NONE : tableTypes.get(0);
    }
}
