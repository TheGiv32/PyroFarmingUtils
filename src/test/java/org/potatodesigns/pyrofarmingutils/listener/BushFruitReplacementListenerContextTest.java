package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;

class BushFruitReplacementListenerContextTest {
    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void finishHandlerRunsAfterPyroFarmingAndCanCleanCancelledContexts() throws NoSuchMethodException {
        EventHandler handler = BushFruitReplacementListener.class
                .getMethod("onBushBreakFinish", BlockBreakEvent.class).getAnnotation(EventHandler.class);

        assertEquals(EventPriority.HIGHEST, handler.priority());
        assertFalse(handler.ignoreCancelled());
    }

    @Test
    void eventsWithoutHarvestContextDoNotAllocateADeque() throws ReflectiveOperationException {
        BushFruitReplacementListener listener = new BushFruitReplacementListener(
                null, null, new BushFruitReplacementConfiguration(false, Map.of()));
        Field contextsField = BushFruitReplacementListener.class.getDeclaredField("pendingHarvests");
        contextsField.setAccessible(true);

        var player = MockBukkit.getMock().addPlayer();
        var world = player.getWorld();
        listener.onBushBreakFinish(new BlockBreakEvent(world.getBlockAt(0, 64, 0), player));
        listener.onFruitDrop(new ItemSpawnEvent(world.dropItem(player.getLocation(), new ItemStack(Material.APPLE))));

        assertNull(contextsField.get(listener));
    }

    @Test
    void nestedBreakEventsResolveTheirOwnContextAndUnrelatedEventsAreIgnored() {
        var player = MockBukkit.getMock().addPlayer();
        var world = player.getWorld();
        BlockBreakEvent outerEvent = new BlockBreakEvent(world.getBlockAt(0, 64, 0), player);
        BlockBreakEvent nestedEvent = new BlockBreakEvent(world.getBlockAt(1, 64, 0), player);
        BlockBreakEvent unrelatedEvent = new BlockBreakEvent(world.getBlockAt(2, 64, 0), player);
        var outer = new BushFruitReplacementListener.PendingHarvest(outerEvent, Map.of());
        var nested = new BushFruitReplacementListener.PendingHarvest(nestedEvent, Map.of());
        Deque<BushFruitReplacementListener.PendingHarvest> contexts = new ArrayDeque<>();
        contexts.push(outer);
        contexts.push(nested);

        assertSame(nested, BushFruitReplacementListener.findContext(contexts, nestedEvent));
        assertSame(outer, BushFruitReplacementListener.findContext(contexts, outerEvent));
        assertNull(BushFruitReplacementListener.findContext(contexts, unrelatedEvent));

        contexts.remove(nested);
        assertSame(outer, BushFruitReplacementListener.findContext(contexts, outerEvent));
    }

    @Test
    void dropAssociationRejectsSpawnsFarFromTheHarvestingPlayer() {
        var player = MockBukkit.getMock().addPlayer();
        BlockBreakEvent event = new BlockBreakEvent(player.getWorld().getBlockAt(0, 64, 0), player);
        Location playerLocation = player.getLocation();

        assertTrue(BushFruitReplacementListener.isDropNearHarvestingPlayer(
                event, playerLocation.clone().add(0.5, 0, 0)));
        assertFalse(BushFruitReplacementListener.isDropNearHarvestingPlayer(
                event, playerLocation.clone().add(2, 0, 0)));
    }
}