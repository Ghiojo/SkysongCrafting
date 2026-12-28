package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.recipe.TableTypes;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Which variant sets a VARIANT station offers (pure, so it can be tested). A set's own {@code table_type} decides
 * first, the way a recipe's does; a station's {@code variant_sets} can only add more sets, never remove one.
 */
public final class VariantStations {
    private VariantStations() {}

    /**
     * The sets a station offers, in the order their categories are listed: sorted by each set's {@code order}
     * (lower first). Sets with the same order keep this order: those that chose the station by {@code table_type},
     * by file name, then those only the station's {@code variant_sets} adds, as listed.
     *
     * @param stationKey the station's workstations.yml key
     * @param listed     the station's {@code variant_sets}, as written (may be empty)
     * @param loaded     every loaded set by id, in file-name order
     * @param warn       where warnings go (an entry of {@code variant_sets} that isn't a loaded set)
     */
    public static List<VariantSet> setsFor(String stationKey, List<String> listed, Map<String, VariantSet> loaded,
                                           Consumer<String> warn) {
        Set<VariantSet> sets = new LinkedHashSet<>();
        for (VariantSet set : loaded.values()) {
            if (set.choosesStation(stationKey)) sets.add(set);
        }
        for (String written : listed) {
            String id = written == null ? "" : written.trim();
            VariantSet set = loaded.get(id);
            if (set == null) {
                warn.accept("workstations.yml '" + stationKey + "': variant set '" + id
                        + "' isn't a loaded file in variants/; the station offers the others.");
                continue;
            }
            sets.add(set);
        }
        List<VariantSet> ordered = new ArrayList<>(sets);
        ordered.sort(Comparator.comparingInt(VariantSet::order)); // stable
        return ordered;
    }

    /**
     * Warnings for sets no station will show: a {@code table_type} entry that isn't a loaded VARIANT station, and
     * a set that no loaded VARIANT station offers at all.
     *
     * @param variantStations the loaded VARIANT stations' keys
     * @param otherStations   the loaded workstations of other layouts, which never show variant sets
     * @param offered         the ids of the sets some station offers
     */
    public static void checkSets(Collection<VariantSet> sets, Collection<String> variantStations,
                                 Collection<String> otherStations, Set<String> offered, Consumer<String> warn) {
        for (VariantSet set : sets) {
            String where = "Variant set variants/" + set.id();
            for (String type : TableTypes.unknown(set.tableTypes(), variantStations)) {
                if (otherStations.stream().anyMatch(type::equalsIgnoreCase)) {
                    warn.accept(where + ": table_type '" + type + "' isn't a VARIANT station, so it never shows variant sets.");
                } else {
                    warn.accept(where + ": table_type '" + type + "' isn't a loaded workstation.");
                }
            }
            if (!offered.contains(set.id())) {
                warn.accept(where + ": no VARIANT station offers it. Give it a table_type, or list it in a station's variant_sets.");
            }
        }
    }
}
