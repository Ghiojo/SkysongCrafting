package org.skysongdev.skysongCrafting.data.variants;

import org.skysongdev.skysongCrafting.data.output.steps.OutputStep;
import org.skysongdev.skysongCrafting.data.recipe.RecipeCondition;
import org.skysongdev.skysongCrafting.data.recipe.SkillRequirement;

import java.util.List;

/**
 * One look of a variant category.
 *
 * @param steps       run on a copy of the item (the first fetches it as the pivot); the pivot is the result
 * @param currentWhen when it holds on the item, this is the item's current look; {@code null} when never
 * @param skills      the set's requirements followed by the option's own
 * @param sound       a sound key played when it is applied; {@code null} for the default click
 * @param color       when set, the player picks a colour first and the steps read it as {@code {color}}; else {@code null}
 */
public record VariantOption(String id, String name, List<String> lore, List<SkillRequirement> skills, List<OutputStep> steps,
                            RecipeCondition currentWhen, List<CostEntry> costs, List<String> costLore, String sound,
                            ColorSpec color) {
    public VariantOption {
        lore = List.copyOf(lore);
        skills = List.copyOf(skills);
        steps = List.copyOf(steps);
        costs = List.copyOf(costs);
        costLore = List.copyOf(costLore);
    }
}
