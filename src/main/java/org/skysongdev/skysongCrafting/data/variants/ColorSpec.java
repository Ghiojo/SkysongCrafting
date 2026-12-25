package org.skysongdev.skysongCrafting.data.variants;

import java.util.List;
import java.util.Set;

/**
 * An option's {@code color:}: the player picks a colour, and the option's steps read it as {@code {color}}
 * (an RGB integer, which colour entries and int tags take) or {@code {color_hex}} ({@code #RRGGBB}).
 *
 * @param inputs       how the player may pick: by hex code, by dye, or either
 * @param defaultColor shown in the field and used for the option's icon
 * @param palette      the only codes allowed; empty for any colour
 * @param dyes         what the dye menu accepts, each with how it is used up (one item, or {@code ^N} charges)
 * @param dyeTag       the dye's SkysongItems int tag holding its colour
 * @param blend        whether a dye mixes with the item's current colour instead of replacing it
 * @param current      for blend: a placeholder reading the item's current colour, such as {@code pivot;cmd:color:0}
 */
public record ColorSpec(Set<Input> inputs, int defaultColor, List<Integer> palette, List<CostEntry> dyes, String dyeTag,
                        boolean blend, String current) {
    public enum Input { HEX, DYE }

    public ColorSpec {
        inputs = Set.copyOf(inputs);
        palette = List.copyOf(palette);
        dyes = List.copyOf(dyes);
    }

    /** The dye entry that accepts this crafting id; {@code null} when none does. */
    public CostEntry dyeFor(String craftingId) {
        if (craftingId == null) return null;
        for (CostEntry dye : dyes) if (dye.ids().contains(craftingId.toLowerCase(java.util.Locale.ROOT))) return dye;
        return null;
    }
}
