package org.skysongdev.skysongCrafting.integration.brewing;

import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** A brew waits until the scoop event or the next tick takes it, and is fired at most once. */
class PendingBrewsTest {
    private final UUID player = UUID.randomUUID();

    @Test
    void scoopTakesTheBrewSoTheTickTaskFiresNothing() {
        PendingBrews<String> pending = new PendingBrews<>();
        String brew = new String("beer");
        pending.put(player, brew);

        assertEquals(Optional.of("beer"), pending.take(player));
        assertFalse(pending.takeIfSame(player, brew));
        assertEquals(0, pending.size());
    }

    @Test
    void tickTaskTakesABottledBrewOnce() {
        PendingBrews<String> pending = new PendingBrews<>();
        String brew = new String("beer");
        pending.put(player, brew);

        assertTrue(pending.takeIfSame(player, brew));
        assertFalse(pending.takeIfSame(player, brew));
        assertEquals(Optional.empty(), pending.take(player));
    }

    @Test
    void anEarlierTaskLeavesALaterBrewAlone() {
        PendingBrews<String> pending = new PendingBrews<>();
        String first = new String("beer");
        String second = new String("beer");
        pending.put(player, first);
        pending.put(player, second);

        assertFalse(pending.takeIfSame(player, first));
        assertTrue(pending.takeIfSame(player, second));
    }

    @Test
    void playersDontShareBrews() {
        PendingBrews<String> pending = new PendingBrews<>();
        UUID other = UUID.randomUUID();
        pending.put(player, "beer");

        assertEquals(Optional.empty(), pending.take(other));
        assertEquals(1, pending.size());
    }
}
