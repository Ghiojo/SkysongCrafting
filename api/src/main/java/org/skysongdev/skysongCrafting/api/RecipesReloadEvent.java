package org.skysongdev.skysongCrafting.api;

import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;
import org.jetbrains.annotations.NotNull;

/**
 * {@code /sc reload} finished: recipes, recipe tags, tag groups and outputs were loaded again. Fired on
 * the main thread once per reload, after the fact. Plugins that keep anything derived from
 * {@link Recipes} or {@link RecipeTags} should read it again here.
 *
 * <p>Not fired at server start: plugins that enable after SkysongCrafting can read the recipes in their
 * own {@code onEnable}.
 *
 * @since 1.2.0
 */
public final class RecipesReloadEvent extends Event {
    private static final HandlerList HANDLERS = new HandlerList();

    /** Only SkysongCrafting fires this event. */
    public RecipesReloadEvent() {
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
