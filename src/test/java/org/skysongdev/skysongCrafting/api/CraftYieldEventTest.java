package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** CraftYieldEvent: modifiers, validation, cancelling; YieldResult/YieldOutcome copies. */
class CraftYieldEventTest {
    private static final RecipeInfo RECIPE = new RecipeInfo("shaped/nails", "Nails", "anvil", Set.of("nails"), Set.of("bulk_goods"), List.of());
    private static final YieldSource SHOP = new YieldSource("SkysongEconomy", "<gold>Ironhand Smithy");

    private static Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> method.getName().equals("hashCode") ? 0 : null);
    }

    private static CraftYieldEvent event(boolean locked) {
        YieldResult nails = new YieldResult(new ItemStack(Material.STONE, 4), 4, Set.of("nails"), 0);
        return new CraftYieldEvent(player(), null, RECIPE, false, locked, List.of(nails));
    }

    @Test
    void holdsWhatItWasGiven() {
        CraftYieldEvent event = event(false);
        assertTrue(event.getWorkstation().isEmpty());
        assertEquals(RECIPE, event.getRecipe());
        assertFalse(event.isPreview());
        assertFalse(event.isLocked());
        assertEquals(4, event.getResults().get(0).baseAmount());
        assertEquals(1, event.getResults().get(0).item().getAmount(), "the item copy holds one");
        assertThrows(UnsupportedOperationException.class, () -> event.getResults().clear());
    }

    @Test
    void modifiersAreRecordedInOrderAndVisibleToLaterListeners() {
        CraftYieldEvent event = event(false);
        YieldModifier a = event.percent(SHOP, ResultFilter.withOutputTag("bulk_goods"), 50);
        YieldModifier b = event.flat(SHOP, ResultFilter.entry(0), -1);
        YieldModifier c = event.multiply(SHOP, ResultFilter.all(), 0);

        assertEquals(List.of(a, b, c), event.getModifiers());
        assertEquals(YieldModifier.Kind.PERCENT, a.kind());
        assertEquals(50, a.value());
        assertThrows(UnsupportedOperationException.class, () -> event.getModifiers().clear());
    }

    @Test
    void invalidModifiersThrow() {
        CraftYieldEvent event = event(false);
        assertThrows(IllegalArgumentException.class, () -> event.multiply(SHOP, ResultFilter.all(), -0.5));
        assertThrows(IllegalArgumentException.class, () -> event.percent(SHOP, ResultFilter.all(), Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> event.flat(SHOP, ResultFilter.all(), Double.POSITIVE_INFINITY));
        assertThrows(NullPointerException.class, () -> event.flat(null, ResultFilter.all(), 1));
        assertThrows(IllegalArgumentException.class, () -> ResultFilter.entry(-1));
        assertThrows(IllegalArgumentException.class, ResultFilter::withOutputTag);
        assertThrows(IllegalArgumentException.class, () -> new YieldSource(" ", "label"));
        assertTrue(event.getModifiers().isEmpty());
    }

    @Test
    void cancelWithAMessage() {
        CraftYieldEvent event = event(true);
        assertTrue(event.isLocked());
        assertTrue(event.getCancelMessage().isEmpty());
        event.setCancelled(true);
        event.setCancelMessage(Component.text("Closed for the night"));
        assertTrue(event.isCancelled());
        assertEquals(Component.text("Closed for the night"), event.getCancelMessage().orElseThrow());
    }

    @Test
    void craftFinishedEventCarriesTheYield() {
        WorkstationInfo bench = new WorkstationInfo("world", 1, 2, 3, "anvil", "Anvil", java.util.UUID.randomUUID(), List.of(), false);
        YieldModifier bulk = new YieldModifier(SHOP, ResultFilter.all(), YieldModifier.Kind.PERCENT, 50);
        YieldOutcome outcome = new YieldOutcome(new ItemStack(Material.STONE, 6), 4, 6, Set.of("nails"), 0, List.of(bulk));
        CraftFinishedEvent event = new CraftFinishedEvent(player(), bench, RECIPE, List.of(), List.of(), List.of(outcome), List.of());

        assertEquals(1, event.getYield().size());
        assertEquals(4, event.getYield().get(0).baseAmount());
        assertEquals(6, event.getYield().get(0).finalAmount());
        assertEquals(List.of(bulk), event.getYield().get(0).applied());
        assertTrue(new CraftFinishedEvent(player(), bench, RECIPE, List.of(), List.of()).getYield().isEmpty());
    }
}
