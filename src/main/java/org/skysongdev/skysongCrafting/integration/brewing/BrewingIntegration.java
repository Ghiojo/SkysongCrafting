package org.skysongdev.skysongCrafting.integration.brewing;

import dev.jsinco.brewery.bukkit.api.TheBrewingProjectApi;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.PluginManager;
import org.skysongdev.skysongCrafting.api.BrewCraftedEvent;

/**
 * What SkysongCrafting does with TheBrewingProject: it fires {@link BrewCraftedEvent} for brews, so other
 * plugins can count them as crafts. Everything about brewing items (Skysong items as ingredients and results,
 * clean results, material permissions, scoops) stays in SkysongItems.
 *
 * <p>TheBrewingProject is a soft dependency. Only {@link #enableIfInstalled} may be called without it: the
 * classes that use its API are loaded once it is known to be there.
 */
public final class BrewingIntegration {
    static final String PLUGIN_NAME = "TheBrewingProject";

    private BrewingIntegration() {
    }

    /**
     * Starts listening to TheBrewingProject's cauldrons when it is enabled, and says in the log either way.
     *
     * @return whether brews will fire {@link BrewCraftedEvent}
     */
    public static boolean enableIfInstalled(Plugin plugin) {
        PluginManager plugins = plugin.getServer().getPluginManager();
        if (!plugins.isPluginEnabled(PLUGIN_NAME)) {
            plugin.getLogger().info(PLUGIN_NAME + " isn't installed, so brews aren't crafts.");
            return false;
        }
        return Loaded.enable(plugin);
    }

    /** Holds the code that names TheBrewingProject's classes, so loading BrewingIntegration doesn't need them. */
    private static final class Loaded {
        private static boolean enable(Plugin plugin) {
            TheBrewingProjectApi api = plugin.getServer().getServicesManager().load(TheBrewingProjectApi.class);
            if (api == null) {
                plugin.getLogger().warning(PLUGIN_NAME + " is enabled but its API isn't registered, so brews aren't crafts.");
                return false;
            }
            plugin.getServer().getPluginManager().registerEvents(new BrewExtractListener(plugin, api::getRecipeRegistry, api::getBrewManager), plugin);
            plugin.getLogger().info("Brews taken out of " + PLUGIN_NAME + " cauldrons fire BrewCraftedEvent.");
            return true;
        }
    }
}
