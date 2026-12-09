package org.skysongdev.skysongCrafting.api;

import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * CraftYieldEvent: modifiers, validation, cancelling, and the yield list of CraftFinishedEvent.
 * No ItemStack is created anywhere: Paper can't make one without a running server, so the events are built
 * with empty result lists (YieldResult/YieldOutcome are covered in-game).
 */
class CraftYieldEventTest {
    private static final RecipeInfo RECIPE = new RecipeInfo("shaped/nails", "Nails", "anvil", Set.of("nails"), Set.of("bulk_goods"), List.of());
    private static final YieldSource SHOP = new YieldSource("SkysongEconomy", "<gold>Ironhand Smithy");

    private static Player player() {
        return (Player) Proxy.newProxyInstance(Player.class.getClassLoader(), new Class<?>[]{Player.class},
                (proxy, method, args) -> method.getName().equals("hashCode") ? 0 : null);
    }

    private static CraftYieldEvent event(boolean locked) {
        return new CraftYieldEvent(player(), null, RECIPE, false, locked, List.of());
    }

    @Test
    void holdsWhatItWasGiven() {
        CraftYieldEvent event = event(false);
        assertTrue(event.getWorkstation().isEmpty());
        assertEquals(RECIPE, event.getRecipe());
        assertFalse(event.isPreview());
        assertFalse(event.isLocked());
        assertTrue(event.getResults().isEmpty());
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
    void filtersMatchOnTagsAndEntryIndex() {
        assertTrue(ResultFilter.all().matches(Set.of(), -1));
        assertTrue(ResultFilter.withOutputTag("bulk_goods", "rope").matches(Set.of("nails", "bulk_goods"), 0));
        assertFalse(ResultFilter.withOutputTag("rope").matches(Set.of("nails"), 0));
        assertFalse(ResultFilter.withOutputTag("rope").matches(Set.of(), -1));
        assertTrue(ResultFilter.entry(2).matches(Set.of(), 2));
        assertFalse(ResultFilter.entry(2).matches(Set.of(), -1));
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
    void craftFinishedEventYieldAndRollLists() {
        WorkstationInfo bench = new WorkstationInfo("world", 1, 2, 3, "anvil", "Anvil", java.util.UUID.randomUUID(), List.of(), false);
        RollModifier extraRoll = new RollModifier.Rolls(SHOP, 0, 1);
        CraftFinishedEvent event = new CraftFinishedEvent(player(), bench, RECIPE, List.of(), List.of(), List.of(), List.of(extraRoll));

        assertTrue(event.getYield().isEmpty());
        assertEquals(List.of(extraRoll), event.getRollChanges());
        assertThrows(UnsupportedOperationException.class, () -> event.getRollChanges().clear());
        CraftFinishedEvent old = new CraftFinishedEvent(player(), bench, RECIPE, List.of(), List.of());
        assertTrue(old.getYield().isEmpty());
        assertTrue(old.getRollChanges().isEmpty());
    }
}
