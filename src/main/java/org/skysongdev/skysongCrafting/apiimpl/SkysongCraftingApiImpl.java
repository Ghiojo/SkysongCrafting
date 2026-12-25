package org.skysongdev.skysongCrafting.apiimpl;

import org.skysongdev.skysongCrafting.api.TierLadders;
import org.skysongdev.skysongCrafting.api.Variants;
import org.jetbrains.annotations.NotNull;
import org.skysongdev.skysongCrafting.api.RecipeTags;
import org.skysongdev.skysongCrafting.api.Recipes;
import org.skysongdev.skysongCrafting.api.SkysongCraftingApi;
import org.skysongdev.skysongCrafting.api.Workstations;

/** SkysongCrafting's side of {@link SkysongCraftingApi}, registered with the services manager on enable. */
public final class SkysongCraftingApiImpl implements SkysongCraftingApi {
    /** Raise the minor version when the api module gains something, the major when something changes or goes. */
    public static final String API_VERSION = "1.3.0";

    private final Workstations workstations;
    private final Recipes recipes;
    private final RecipeTags recipeTags;
    private final Variants variants = new VariantsImpl();
    private final TierLadders tierLadders = new TierLaddersImpl();

    public SkysongCraftingApiImpl(Workstations workstations, Recipes recipes, RecipeTags recipeTags) {
        this.workstations = workstations;
        this.recipes = recipes;
        this.recipeTags = recipeTags;
    }

    @Override
    public @NotNull String apiVersion() {
        return API_VERSION;
    }

    @Override
    public @NotNull Workstations workstations() {
        return workstations;
    }

    @Override
    public @NotNull Recipes recipes() {
        return recipes;
    }

    @Override
    public @NotNull RecipeTags recipeTags() {
        return recipeTags;
    }

    @Override
    public @NotNull Variants variants() {
        return variants;
    }

    @Override
    public @NotNull TierLadders tierLadders() {
        return tierLadders;
    }
}
