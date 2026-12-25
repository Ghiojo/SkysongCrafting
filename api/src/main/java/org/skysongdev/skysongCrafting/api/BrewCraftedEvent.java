package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * A player took a brew out of a TheBrewingProject cauldron: the brew is made, and its ingredients are used.
 * This is the brewing counterpart of {@link CraftFinishedEvent}, so plugins that react to crafts (paying for
 * them, counting them, giving experience) can treat brews the same way. Only fired when TheBrewingProject is
 * installed.
 *
 * <p>Fired on the main thread once per brew taken out, whether with a glass bottle or with a SkysongItems
 * scoop, one tick after TheBrewingProject handed the brew out. It is not fired when the extraction was
 * cancelled, nor for a brew that matches no TheBrewingProject recipe (a failed brew), nor when a brew is
 * later taken out of a distillery or a barrel: those only work on a brew that was already made, and the same
 * brew could be put in and taken out again.
 *
 * <p>{@link #getRecipe()} describes the TheBrewingProject recipe as a SkysongCrafting {@link RecipeInfo}, so
 * recipe tags work on brews too: its id is {@code brewing/<recipe>} and {@code recipe_tags.yml}'s
 * {@code by_recipe} can tag it (for example {@code "brewing/*": [brews]}).
 *
 * <p>Everything it holds is a copy taken when the brew was taken out: changing it changes nothing in the
 * game. It can't be cancelled: the brew is already out.
 *
 * @since 1.4.0
 */
public final class BrewCraftedEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final String world;
    private final int x;
    private final int y;
    private final int z;
    private final RecipeInfo recipe;
    private final ItemStack result;
    private final double score;
    private final String quality;
    private final boolean completed;
    private final List<UUID> brewers;
    private final String scoop;

    /**
     * Only SkysongCrafting fires this event. The result is copied.
     *
     * @param player    the player who took the brew out
     * @param world     the cauldron's world name
     * @param x         the cauldron's block x
     * @param y         the cauldron's block y
     * @param z         the cauldron's block z
     * @param recipe    the TheBrewingProject recipe the brew is closest to, see {@link #getRecipe()}
     * @param result    the item the player was given
     * @param score     the brew's score for that recipe, see {@link #getScore()}
     * @param quality   the brew's quality ({@code BAD}, {@code GOOD} or {@code EXCELLENT}), or null when its
     *                  score is too low for any
     * @param completed whether the brew went through every step of its recipe
     * @param brewers   the players who brewed it, see {@link #getBrewers()}
     * @param scoop     the SkysongItems scoop it was taken out with, or null for a glass bottle
     */
    public BrewCraftedEvent(@NotNull Player player, @NotNull String world, int x, int y, int z,
                            @NotNull RecipeInfo recipe, @NotNull ItemStack result, double score,
                            @Nullable String quality, boolean completed, @NotNull List<UUID> brewers,
                            @Nullable String scoop) {
        this.player = Objects.requireNonNull(player, "player");
        this.world = Objects.requireNonNull(world, "world");
        this.x = x;
        this.y = y;
        this.z = z;
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.result = Objects.requireNonNull(result, "result").clone();
        this.score = score;
        this.quality = quality;
        this.completed = completed;
        this.brewers = List.copyOf(Objects.requireNonNull(brewers, "brewers"));
        this.scoop = scoop;
    }

    /** @return the player who took the brew out */
    public @NotNull Player getPlayer() {
        return player;
    }

    /** @return the name of the cauldron's world */
    public @NotNull String getWorld() {
        return world;
    }

    /** @return the cauldron's block x */
    public int getX() {
        return x;
    }

    /** @return the cauldron's block y */
    public int getY() {
        return y;
    }

    /** @return the cauldron's block z */
    public int getZ() {
        return z;
    }

    /**
     * The TheBrewingProject recipe the brew is closest to. Its {@link RecipeInfo#id() id} is
     * {@code brewing/<recipe>}, its {@link RecipeInfo#name() name} the TheBrewingProject recipe name, its
     * {@link RecipeInfo#tableType() table type} {@value RecipeInfo#BREWING_CAULDRON} and its
     * {@link RecipeInfo#type() type} {@value RecipeInfo#BREW_TYPE}. Its tags are the ones
     * {@code recipe_tags.yml} gives that id, with their groups; it has no skill requirements.
     *
     * @return the recipe
     */
    public @NotNull RecipeInfo getRecipe() {
        return recipe;
    }

    /** @return the TheBrewingProject recipe name, such as {@code wheat_beer}: {@link #getRecipe()}'s id without {@code brewing/} */
    public @NotNull String getBrewRecipe() {
        return recipe.id().substring(RecipeInfo.BREW_ID_PREFIX.length());
    }

    /** @return a copy of the item the player was given */
    public @NotNull ItemStack getResult() {
        return result.clone();
    }

    /**
     * How well the brew follows its recipe when it is taken out, as TheBrewingProject scores it (higher is
     * better; {@link #getQuality()} is the same score in TheBrewingProject's quality bands).
     *
     * @return the score
     */
    public double getScore() {
        return score;
    }

    /** @return the brew's quality, {@code BAD}, {@code GOOD} or {@code EXCELLENT}; empty when its score is too low for any */
    public @NotNull Optional<String> getQuality() {
        return Optional.ofNullable(quality);
    }

    /**
     * @return whether the brew went through every step of its recipe; false when it still needs distilling
     *         or ageing
     */
    public boolean isCompleted() {
        return completed;
    }

    /**
     * The players who brewed it, in TheBrewingProject's order.
     * They can differ from {@link #getPlayer()}: anyone may take a brew out of a cauldron they can use.
     *
     * @return the brewers; unmodifiable, empty when TheBrewingProject recorded none
     */
    public @NotNull List<UUID> getBrewers() {
        return brewers;
    }

    /** @return the name of the SkysongItems scoop the brew was taken out with; empty for a glass bottle */
    public @NotNull Optional<String> getScoop() {
        return Optional.ofNullable(scoop);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
