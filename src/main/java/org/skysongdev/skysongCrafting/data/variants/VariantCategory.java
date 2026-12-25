package org.skysongdev.skysongCrafting.data.variants;

import java.util.List;

/**
 * A page of options in a variant set.
 *
 * @param icon       a material name for the category button
 * @param showLocked whether options the player can't use are listed (marked with the reason) or hidden
 */
public record VariantCategory(String id, String name, String icon, boolean showLocked, List<VariantOption> options) {
    public VariantCategory {
        options = List.copyOf(options);
    }
}
