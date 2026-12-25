package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;

import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * One file in {@code variants/}: which items it applies to, and its categories of looks.
 *
 * @param accepts crafting ids (lowercase, #tags expanded) the set applies to
 * @param where   checks the item must also pass, read as {@code marked:0}
 */
public record VariantSet(String id, Set<String> accepts, List<RecipeCondition> where, List<VariantCategory> categories) {
    public VariantSet {
        accepts = Set.copyOf(accepts);
        where = List.copyOf(where);
        categories = List.copyOf(categories);
    }

    public boolean accepts(String craftingId) {
        return craftingId != null && accepts.contains(craftingId.toLowerCase(Locale.ROOT));
    }
}
