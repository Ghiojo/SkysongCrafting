/**
 * SkysongCrafting's public API. Start at {@link org.skysongdev.skysongCrafting.api.SkysongCraftingApi#get()}
 * to read placed workstations, recipes and recipe tags, and listen to
 * {@link org.skysongdev.skysongCrafting.api.CraftFinishedEvent},
 * {@link org.skysongdev.skysongCrafting.api.BrewCraftedEvent},
 * {@link org.skysongdev.skysongCrafting.api.CraftYieldEvent},
 * {@link org.skysongdev.skysongCrafting.api.CraftRollEvent},
 * {@link org.skysongdev.skysongCrafting.api.RecipesReloadEvent},
 * {@link org.skysongdev.skysongCrafting.api.WorkstationCreateEvent},
 * {@link org.skysongdev.skysongCrafting.api.WorkstationRemoveEvent} and
 * {@link org.skysongdev.skysongCrafting.api.WorkstationAccessEvent}.
 * {@link org.skysongdev.skysongCrafting.api.Workstations},
 * {@link org.skysongdev.skysongCrafting.api.Recipes} and {@link org.skysongdev.skysongCrafting.api.RecipeTags}
 * are also registered on their own with the Bukkit services manager.
 * <p>
 * Only the classes in this package are published API. Everything else in SkysongCrafting can change
 * without notice.
 */
package org.skysongdev.skysongCrafting.api;
