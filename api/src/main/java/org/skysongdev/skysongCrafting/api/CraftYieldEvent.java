package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Lets other plugins change how much a craft makes. Fired on the main thread once per craft, for every
 * output type, after the result items are made and before anything is consumed or placed.
 *
 * <p>Listeners never set amounts. They add {@link YieldModifier}s with {@link #percent}, {@link #flat} and
 * {@link #multiply}, each naming its {@link YieldSource} and the results it applies to with a
 * {@link ResultFilter}. Later listeners can see earlier ones with {@link #getModifiers()}. When every
 * listener has run, SkysongCrafting works out each result on its own:
 * <pre>
 * amount = base × (product of multiply factors) × (1 + (sum of percents) / 100) + (sum of flat amounts)
 * </pre>
 * using only the modifiers whose filter matches that result. The amount is then rounded ({@code yield.rounding}
 * in config.yml: {@code chance} turns 2.5 into 2 or 3 with even odds; {@code down}, {@code up},
 * {@code nearest}) and clamped to at least {@code yield.min_amount} and at most
 * {@code base × yield.max_multiplier}. A result no modifier matches keeps exactly its base amount, so with
 * no modifiers nothing changes.
 *
 * <p>When the recipe's yield is {@link #isLocked() locked} the event still fires, so listeners can read and
 * cancel it, but amount modifiers are ignored. Recipes say {@code yield: open} or {@code yield: locked};
 * {@code random_id} and {@code composite} outputs are locked unless the recipe says otherwise.
 *
 * <p>Cancelling refuses the craft like an unmet condition: nothing is consumed or made, and the player sees
 * {@link #setCancelMessage(Component) the cancel message}.
 *
 * <p>The event is also fired with {@link #isPreview()} true while the craft button is drawn, to show the
 * outcome in its lore. The button is redrawn often, so listeners must not have side effects in a preview
 * (no charging money, no counting uses, no messages): only add modifiers or cancel.
 *
 * @since 1.2.0
 */
public final class CraftYieldEvent extends Event implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();

    private final Player player;
    private final WorkstationInfo workstation;
    private final RecipeInfo recipe;
    private final boolean preview;
    private final boolean locked;
    private final List<YieldResult> results;
    private final List<YieldModifier> modifiers = new ArrayList<>();
    private boolean cancelled;
    private Component cancelMessage;

    /**
     * Only SkysongCrafting fires this event.
     *
     * @param workstation the placed workstation, or null when the craft has none
     */
    public CraftYieldEvent(@NotNull Player player, @Nullable WorkstationInfo workstation, @NotNull RecipeInfo recipe,
                           boolean preview, boolean locked, @NotNull List<YieldResult> results) {
        this.player = Objects.requireNonNull(player, "player");
        this.workstation = workstation;
        this.recipe = Objects.requireNonNull(recipe, "recipe");
        this.preview = preview;
        this.locked = locked;
        this.results = List.copyOf(Objects.requireNonNull(results, "results"));
    }

    /** @return the player crafting, or looking at the craft button in a preview */
    public @NotNull Player getPlayer() {
        return player;
    }

    /** @return the placed workstation the craft is made on; empty if there is none */
    public @NotNull Optional<WorkstationInfo> getWorkstation() {
        return Optional.ofNullable(workstation);
    }

    /** @return the recipe being crafted, with its recipe tags */
    public @NotNull RecipeInfo getRecipe() {
        return recipe;
    }

    /**
     * @return true while the craft button is being drawn: nothing is crafted, and listeners must have no side
     *         effects; false for a real craft
     */
    public boolean isPreview() {
        return preview;
    }

    /** @return true when the recipe's yield is locked: amount modifiers are accepted but ignored */
    public boolean isLocked() {
        return locked;
    }

    /**
     * The results before any modifier, in output order. For a random output these are the entries that were
     * rolled (in a preview, one per entry, since nothing is rolled yet). For a composite output there is one
     * result per {@code save} step, with entry index {@code -1} and no output tags (composite outputs aren't
     * run in a preview, so a preview of one has no results).
     *
     * @return the results; unmodifiable
     */
    public @NotNull List<YieldResult> getResults() {
        return results;
    }

    /**
     * Adds a percentage of the base amount to the results the filter matches.
     *
     * @param percent {@code +50} for 50% more, {@code -25} for 25% less; percentages of several modifiers add up
     * @return the modifier added
     * @throws IllegalArgumentException when percent is not a finite number
     */
    public @NotNull YieldModifier percent(@NotNull YieldSource source, @NotNull ResultFilter filter, double percent) {
        return add(new YieldModifier(source, filter, YieldModifier.Kind.PERCENT, percent));
    }

    /**
     * Adds a fixed amount, after percentages, to the results the filter matches.
     *
     * @param amount how many more (negative for fewer); flat amounts of several modifiers add up
     * @return the modifier added
     * @throws IllegalArgumentException when amount is not a finite number
     */
    public @NotNull YieldModifier flat(@NotNull YieldSource source, @NotNull ResultFilter filter, double amount) {
        return add(new YieldModifier(source, filter, YieldModifier.Kind.FLAT, amount));
    }

    /**
     * Multiplies the base amount of the results the filter matches.
     *
     * @param factor 0 or more; factors of several modifiers multiply together
     * @return the modifier added
     * @throws IllegalArgumentException when factor is negative or not a finite number
     */
    public @NotNull YieldModifier multiply(@NotNull YieldSource source, @NotNull ResultFilter filter, double factor) {
        return add(new YieldModifier(source, filter, YieldModifier.Kind.MULTIPLY, factor));
    }

    private YieldModifier add(YieldModifier modifier) {
        modifiers.add(modifier);
        return modifier;
    }

    /** @return every modifier added so far, in the order they were added; unmodifiable */
    public @NotNull List<YieldModifier> getModifiers() {
        return Collections.unmodifiableList(modifiers);
    }

    @Override
    public boolean isCancelled() {
        return cancelled;
    }

    /** Cancelling refuses the craft: nothing is consumed or made. */
    @Override
    public void setCancelled(boolean cancel) {
        this.cancelled = cancel;
    }

    /**
     * @param message what the player is told when the craft is refused (and what the craft button shows in a
     *                preview); null for a generic message
     */
    public void setCancelMessage(@Nullable Component message) {
        this.cancelMessage = message;
    }

    /** @return the message set by {@link #setCancelMessage(Component)}; empty when none was set */
    public @NotNull Optional<Component> getCancelMessage() {
        return Optional.ofNullable(cancelMessage);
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
