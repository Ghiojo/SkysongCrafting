package org.skysongdev.skysongCrafting.api;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Reads the recipes SkysongCrafting has loaded. Get it with {@link SkysongCraftingApi#recipes()} or
 * {@code Bukkit.getServicesManager().load(Recipes.class)}, and use it on the main thread.
 *
 * <p>Only recipes that loaded are listed: a file refused at load (bad output, invalid skill...) is not.
 * {@code /sc reload} replaces every recipe; {@link RecipesReloadEvent} says when that happened. The
 * {@link RecipeInfo} values are snapshots, so read them again after a reload.
 *
 * <p>The tag queries use each recipe's {@link RecipeInfo#tags() expanded tags}, so asking for a group
 * finds every recipe that has one of its members.
 *
 * @since 1.2.0
 */
public interface Recipes {
    /**
     * @param id a recipe id, such as {@code shaped/iron_sword} (see {@link RecipeInfo#id()})
     * @return the recipe with that id; empty when no loaded recipe has it
     */
    Optional<RecipeInfo> byId(String id);

    /** @return every loaded recipe, sorted by id; unmodifiable */
    List<RecipeInfo> all();

    /**
     * @param tag a recipe tag or group
     * @return the recipes that have it, sorted by id; unmodifiable
     */
    List<RecipeInfo> withTag(String tag);

    /**
     * @param tags recipe tags or groups
     * @return the recipes that have at least one of them, sorted by id; empty for no tags; unmodifiable
     */
    List<RecipeInfo> withAnyTag(Collection<String> tags);

    /**
     * @param tags recipe tags or groups
     * @return the recipes that have every one of them, sorted by id; every recipe for no tags; unmodifiable
     */
    List<RecipeInfo> withAllTags(Collection<String> tags);
}
