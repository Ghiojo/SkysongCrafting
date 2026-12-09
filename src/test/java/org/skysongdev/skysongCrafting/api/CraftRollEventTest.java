package org.skysongdev.skysongCrafting.api;

import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** CraftRollEvent holds its entries and records modifiers in order. */
class CraftRollEventTest {
    private static final YieldSource FARM = new YieldSource("SkysongEconomy", "<green>Greenfield Farm");

    private static Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> method.getName().equals("hashCode") ? 0 : null);
    }

    @Test
    void recordsModifiersInOrder() {
        List<RollEntry> entries = List.of(new RollEntry(0, "flax", 0.7, Set.of()), new RollEntry(1, "flax_waste", 0.3, Set.of("undesirable")));
        CraftRollEvent event = new CraftRollEvent(player(), null, new RecipeInfo("shapeless/flax", "Flax", "farm"), true, entries, new RollRange(1, 2));

        assertTrue(event.isPreview());
        assertTrue(event.getWorkstation().isEmpty());
        assertEquals(entries, event.getEntries());
        assertEquals(new RollRange(1, 2), event.getBaseRolls());

        RollModifier a = event.weight(FARM, Set.of("undesirable"), 0.6);
        RollModifier b = event.weightOf(FARM, 0, 1.2);
        RollModifier c = event.rolls(FARM, 0, 1);
        assertEquals(List.of(a, b, c), event.getModifiers());
        assertThrows(UnsupportedOperationException.class, () -> event.getModifiers().clear());
        assertThrows(IllegalArgumentException.class, () -> event.weight(FARM, Set.of("x"), -0.1));
        assertEquals(3, event.getModifiers().size());
    }
}
