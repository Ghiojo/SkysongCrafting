package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The brew crafted event refuses missing values. Its getters need a real ItemStack, which Paper only makes on a
 * running server, so they are checked in-game.
 */
class BrewCraftedEventTest {
    private static final RecipeInfo RECIPE = new RecipeInfo("brewing/wheat_beer", "wheat_beer",
            RecipeInfo.BREWING_CAULDRON, java.util.Set.of(), java.util.Set.of(), List.of(), RecipeInfo.BREW_TYPE);

    private static Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> method.getName().equals("hashCode") ? 0 : null);
    }

    @Test
    void refusesMissingValues() {
        assertThrows(NullPointerException.class, () -> new BrewCraftedEvent(null, "world", 0, 0, 0, RECIPE,
                null, 0, null, false, List.of(), null));
        assertThrows(NullPointerException.class, () -> new BrewCraftedEvent(player(), null, 0, 0, 0, RECIPE,
                null, 0, null, false, List.of(), null));
        assertThrows(NullPointerException.class, () -> new BrewCraftedEvent(player(), "world", 0, 0, 0, null,
                null, 0, null, false, List.of(), null));
        assertThrows(NullPointerException.class, () -> new BrewCraftedEvent(player(), "world", 0, 0, 0, RECIPE,
                null, 0, null, false, List.of(), null));
    }

    @Test
    void brewRecipesAreMarkedAsBrews() {
        assertTrue(RECIPE.isBrew());
        assertTrue(RECIPE.id().startsWith(RecipeInfo.BREW_ID_PREFIX));
    }
}
