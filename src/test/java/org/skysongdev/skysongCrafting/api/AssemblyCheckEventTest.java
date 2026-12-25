package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class AssemblyCheckEventTest {
    private static final RecipeInfo RECIPE = new RecipeInfo("assembly/cook_dish", "Cook a dish", "cooking_table", Set.of(), Set.of(), List.of());
    private static final YieldSource STOVE = new YieldSource("SkysongEconomy", "<gold>Fine stove");
    private static final AssemblyBudget MEAL = new AssemblyBudget("meal_space", "Meal space", 3, 3, 0);

    private static Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> method.getName().equals("hashCode") ? 0 : null);
    }

    @Test
    void holdsWhatItWasGiven() {
        AssemblyCheckEvent event = new AssemblyCheckEvent(player(), null, RECIPE, true, List.of(MEAL));
        assertTrue(event.isPreview());
        assertTrue(event.getWorkstation().isEmpty());
        assertEquals(List.of(MEAL), event.getBudgets());
        assertEquals(MEAL, event.getBudget("meal_space").orElseThrow());
        assertTrue(event.getBudget("spice").isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> event.getBudgets().clear());
    }

    @Test
    void capacityChangesAreRecordedInOrder() {
        AssemblyCheckEvent event = new AssemblyCheckEvent(player(), null, RECIPE, false, List.of(MEAL));
        CapacityModifier a = event.addCapacity(STOVE, "meal_space", 1);
        CapacityModifier b = event.addCapacity(STOVE, "meal_space", -0.5);
        assertEquals(List.of(a, b), event.getModifiers());
        assertThrows(UnsupportedOperationException.class, () -> event.getModifiers().clear());
        assertThrows(IllegalArgumentException.class, () -> event.addCapacity(STOVE, "meal_space", Double.NaN));
    }

    @Test
    void cancellingCarriesAMessage() {
        AssemblyCheckEvent event = new AssemblyCheckEvent(player(), null, RECIPE, false, List.of(MEAL));
        assertFalse(event.isCancelled());
        event.setCancelled(true);
        event.setCancelMessage(Component.text("The kitchen is closed"));
        assertTrue(event.isCancelled());
        assertEquals(Component.text("The kitchen is closed"), event.getCancelMessage().orElseThrow());
    }
}
