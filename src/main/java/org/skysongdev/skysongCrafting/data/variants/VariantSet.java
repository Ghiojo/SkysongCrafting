package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.TableTypes;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One file in {@code variants/}: which items it applies to, which stations offer it, and its categories of looks.
 *
 * @param accepts    crafting ids (lowercase, #tags expanded) the set applies to
 * @param where      checks the item must also pass, read as {@code marked:0}
 * @param tableTypes the VARIANT stations that offer it, as recipes write {@code table_type}: keys or {@code ANY};
 *                   empty when the file has no {@code table_type} (then only stations listing it in
 *                   {@code variant_sets} offer it)
 * @param order      where its categories go when several sets apply to an item: lower first (default 0)
 */
public record VariantSet(String id, Set<String> accepts, List<RecipeCondition> where, List<VariantCategory> categories,
                         List<String> tableTypes, int order) {
    public VariantSet {
        accepts = Set.copyOf(accepts);
        where = List.copyOf(where);
        categories = List.copyOf(categories);
        tableTypes = List.copyOf(tableTypes);
    }

    /** A set without {@code table_type} or {@code order}. */
    public VariantSet(String id, Set<String> accepts, List<RecipeCondition> where, List<VariantCategory> categories) {
        this(id, accepts, where, categories, List.of(), 0);
    }

    public boolean accepts(String craftingId) {
        return craftingId != null && accepts.contains(craftingId.toLowerCase(Locale.ROOT));
    }

    /** Whether its own {@code table_type} names this station (its workstations.yml key), or is {@code ANY}. */
    public boolean choosesStation(String stationKey) {
        return !tableTypes.isEmpty() && TableTypes.allows(tableTypes, stationKey);
    }
}
