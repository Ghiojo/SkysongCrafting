package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Lets other plugins change how a {@code random} output rolls. Fired on the main thread once per craft of a
 * recipe with a random output, before it is rolled, and before {@link CraftYieldEvent}.
 *
 * <p>Listeners add {@link RollModifier}s: {@link #weight} and {@link #weightOf} multiply entries' weights,
 * {@link #rolls} changes how many times the output is rolled. Later listeners can see earlier ones with
 * {@link #getModifiers()}. When every listener has run, each entry's weight is its base chance times all
 * the factors that match it, and the weights are scaled to add up to 1 again, as SkysongCrafting does with
 * {@code chances}. If every weight ends up 0, the base chances are used and a warning is logged once per
 * recipe. The roll range is the base range plus every {@code rolls} change, never below 0 and with the
 * fewest never above the most. A recipe's {@code yield: locked} does not lock rolls.
 *
 * <p>Not cancellable: to refuse a craft, cancel {@link CraftYieldEvent}.
 *
 * <p>The event is also fired with {@link #isPreview()} true while the craft button is drawn, to show the
 * adjusted chances. The button is redrawn often, so listeners must not have side effects in a preview.
 *
 * @since 1.2.0
 */
public final class CraftRollEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkstationInfo workstation;
    private final RecipeInfo recipe;
    private final boolean preview;
    private final List<RollEntry> entries;
    private final RollRange baseRolls;
    private final List<RollModifier> modifiers = new ArrayList<>();

    /**
     * Only SkysongCrafting fires this event.
     *
     * @param workstation the placed workstation, or null when the craft has none
     */
    public CraftRollEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull RecipeInfo recipe,
                          boolean preview, @NotNull List<RollEntry> entries, @NotNull RollRange baseRolls) {
        this.player = Objects.requireNonNull(player, "player");
        this.workstation = workstation;
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.preview = preview;
        this.entries = List.copyOf(Objects.requireNonNull(entries, "entries"));
        this.baseRolls = Objects.requireNonNull(baseRolls, "baseRolls");
    }

    /** @return the player crafting, or looking at the craft button in a preview */
    public @NotNull Player getPlayer() {
        return player;
    }

    /** @return the placed workstation the craft is made on; empty if there is none */
    public @NotNull java.util.Optional<WorkstationInfo> getWorkstation() {
        return java.util.Optional.ofNullable(workstation);
    }

    /** @return the recipe being crafted, with its recipe tags */
    public @NotNull RecipeInfo getRecipe() {
        return recipe;
    }

    /** @return true while the craft button is being drawn: nothing is rolled, and listeners must have no side effects */
    public boolean isPreview() {
        return preview;
    }

    /** @return the output's entries that loaded, in file order; unmodifiable */
    public @NotNull List<RollEntry> getEntries() {
        return entries;
    }

    /** @return the roll range from the output file ({@code rolls_lower_bound} to {@code rolls_upper_bound}) */
    public @NotNull RollRange getBaseRolls() {
        return baseRolls;
    }

    /**
     * Multiplies the weight of every entry having at least one of these output tags.
     *
     * @param outputTags output tags (expanded, so groups work); not empty
     * @param factor     0 or more; 0.6 makes those entries 40% less likely before re-scaling
     * @return the modifier added
     * @throws IllegalArgumentException when the factor is negative or not finite, or no tag is given
     */
    public @NotNull RollModifier.Weight weight(@NotNull YieldSource source, @NotNull Set<String> outputTags, double factor) {
        return add(new RollModifier.Weight(source, outputTags, factor));
    }

    /**
     * Multiplies the weight of one entry.
     *
     * @param index  the entry's position in {@code output_items}, from 0
     * @param factor 0 or more
     * @return the modifier added
     * @throws IllegalArgumentException when the factor is negative or not finite, or the index is negative
     */
    public @NotNull RollModifier.WeightOf weightOf(@NotNull YieldSource source, int index, double factor) {
        return add(new RollModifier.WeightOf(source, index, factor));
    }

    /**
     * Changes how many times the output is rolled.
     *
     * @param extraMin added to the fewest rolls (negative takes away)
     * @param extraMax added to the most rolls (negative takes away)
     * @return the modifier added
     */
    public @NotNull RollModifier.Rolls rolls(@NotNull YieldSource source, int extraMin, int extraMax) {
        return add(new RollModifier.Rolls(source, extraMin, extraMax));
    }

    private <T extends RollModifier> T add(T modifier) {
        modifiers.add(modifier);
        return modifier;
    }

    /** @return every modifier added so far, in the order they were added; unmodifiable */
    public @NotNull List<RollModifier> getModifiers() {
        return Collections.unmodifiableList(modifiers);
    }

    @Override
    public @NotNull HandlerList getHandlers() {
        return HANDLERS;
    }

    /** @return the handler list Bukkit uses for this event */
    public static @NotNull HandlerList getHandlerList() {
        return HANDLERS;
    }
}
