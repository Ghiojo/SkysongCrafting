package org.skysongdev.skysongCrafting.integration.brewing;

import dev.jsinco.brewery.api.brew.Brew;
import dev.jsinco.brewery.api.brew.BrewManager;
import dev.jsinco.brewery.api.brew.BrewQuality;
import dev.jsinco.brewery.api.brew.BrewScore;
import dev.jsinco.brewery.api.recipe.Recipe;
import dev.jsinco.brewery.api.recipe.RecipeRegistry;
import dev.jsinco.brewery.api.vector.BreweryLocation;
import dev.jsinco.brewery.bukkit.api.event.transaction.CauldronExtractEvent;
import dev.jsinco.brewery.bukkit.api.transaction.ItemSource;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.skysongdev.skysongCrafting.api.BrewCraftedEvent;
import org.skysongdev.skysongCrafting.api.RecipeInfo;
import org.skysongdev.skysongCrafting.data.tags.RecipeCatalog;
import org.skysongdev.skysongitems.api.event.BrewScoopEvent;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Fires {@link BrewCraftedEvent} when a brew is taken out of a TheBrewingProject cauldron, with a glass bottle
 * or a SkysongItems scoop. Both fire TheBrewingProject's {@link CauldronExtractEvent}; a scoop then fires
 * {@link BrewScoopEvent} in the same call, and that one can still be cancelled. So each extraction waits in
 * {@link PendingBrews}: the scoop event fires or drops it, and a task one tick later fires it for a glass
 * bottle. Only created when TheBrewingProject is installed.
 */
final class BrewExtractListener implements Listener {
    private final Plugin plugin;
    private final Supplier<RecipeRegistry<ItemStack>> recipes;
    private final Supplier<BrewManager<ItemStack>> brews;
    private final PendingBrews<Extraction> pending = new PendingBrews<>();

    BrewExtractListener(Plugin plugin, Supplier<RecipeRegistry<ItemStack>> recipes,
                        Supplier<BrewManager<ItemStack>> brews) {
        this.plugin = plugin;
        this.recipes = recipes;
        this.brews = brews;
    }

    /** A brew is out of the cauldron, unless a scoop event cancels it right after. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onCauldronExtract(CauldronExtractEvent event) {
        Player player = event.getPlayer();
        ItemSource handedOut = event.getItemResult();
        ItemStack result = handedOut.get();
        Brew brew = brewOf(event, handedOut, result);
        Optional<Recipe<ItemStack>> recipe = brew.closestRecipe(recipes.get());
        if (player == null || recipe.isEmpty()) {
            return;
        }
        Extraction extraction = new Extraction(player, event.getCauldron().position(), brew, recipe.get(), result);
        pending.put(player.getUniqueId(), extraction);
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (pending.takeIfSame(player.getUniqueId(), extraction)) {
                fire(extraction, extraction.result(), null);
            }
        });
    }

    /** A scoop takes the brew out: fire with what the scoop gives, or not at all when it was cancelled. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBrewScoop(BrewScoopEvent event) {
        pending.take(event.getPlayer().getUniqueId()).ifPresent(extraction -> {
            if (!event.isCancelled()) {
                fire(extraction, event.getResult(), event.getScoop().name());
            }
        });
    }

    /**
     * The brew the player is given: listeners may have replaced the result (SkysongItems swaps clean results for
     * a fresh copy of their template, which carries no brew data), so it is read from the result when it can be,
     * and otherwise is the brew that came out of the cauldron.
     */
    @SuppressWarnings("deprecation") // getBrewSource has no replacement in 3.5.3; it is only the fallback.
    private Brew brewOf(CauldronExtractEvent event, ItemSource handedOut, ItemStack result) {
        if (handedOut instanceof ItemSource.BrewBasedSource source) {
            return source.brew();
        }
        return brews.get().fromItem(result).orElseGet(() -> event.getBrewSource().brew());
    }

    private void fire(Extraction extraction, ItemStack result, String scoop) {
        Brew brew = extraction.brew();
        Recipe<ItemStack> recipe = extraction.recipe();
        BrewScore score = brew.score(recipe);
        BreweryLocation at = extraction.at();
        RecipeInfo info = BrewRecipes.info(recipe.getRecipeName(), RecipeCatalog.current().tagIndex());
        Bukkit.getPluginManager().callEvent(new BrewCraftedEvent(extraction.player(), worldName(at),
                at.x(), at.y(), at.z(), info, result, score.score(),
                brew.quality(recipe).map(BrewQuality::name).orElse(null), score.completed(),
                List.copyOf(brew.getBrewers()), scoop));
    }

    private static String worldName(BreweryLocation at) {
        World world = Bukkit.getWorld(at.worldUuid());
        return world != null ? world.getName() : at.worldUuid().toString();
    }

    /** One brew taken out, as it was when TheBrewingProject handed it out. */
    private record Extraction(Player player, BreweryLocation at, Brew brew, Recipe<ItemStack> recipe,
                              ItemStack result) {
    }
}
