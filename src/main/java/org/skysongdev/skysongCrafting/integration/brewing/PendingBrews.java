package org.skysongdev.skysongCrafting.integration.brewing;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Brews taken out of a cauldron whose {@code BrewCraftedEvent} hasn't been fired yet, at most one per player.
 *
 * <p>TheBrewingProject's glass bottle and SkysongItems' scoops both fire TheBrewingProject's cauldron extract
 * event, and a scoop then fires SkysongItems' scoop event, which can still be cancelled. Both happen in the same
 * call, so a brew waits here: the scoop event takes it straight away (to fire with the scoop, or drop it when
 * cancelled), and a task one tick later fires whatever is left, which was a glass bottle.
 *
 * <p>Main thread only.
 *
 * @param <T> what is kept for each brew
 */
final class PendingBrews<T> {
    private final Map<UUID, T> pending = new HashMap<>();

    /** Keeps the player's brew, replacing one still waiting. */
    void put(UUID player, T brew) {
        pending.put(player, brew);
    }

    /** Takes the player's waiting brew, whatever it is. */
    Optional<T> take(UUID player) {
        return Optional.ofNullable(pending.remove(player));
    }

    /** Takes the player's waiting brew only if it is still this one, the same object, and not a later brew. */
    boolean takeIfSame(UUID player, T brew) {
        if (pending.get(player) != brew) {
            return false;
        }
        pending.remove(player);
        return true;
    }

    /** @return how many brews are waiting */
    int size() {
        return pending.size();
    }
}
