package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Constructor;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.potatodesigns.pyrofarmingutils.items.ItemsAdderWateringCan;
import org.potatodesigns.pyrofarmingutils.items.ItemsAdderWateringCans;
import org.potatodesigns.pyrofarmingutils.items.WateringCanDefinition;
import org.potatodesigns.pyrofarmingutils.message.MessageService;

class WateringCanListenerTest {
    private static final String TYPE_ID = "test";
    private static final int CAPACITY = 4;

    private JavaPlugin plugin;
    private org.bukkit.entity.Player player;
    private ItemsAdderWateringCans wateringCans;
    private WateringCanListener listener;

    @BeforeEach
    void startServer() throws ReflectiveOperationException {
        MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        player = MockBukkit.getMock().addPlayer();
        wateringCans = createWateringCans();
        listener = new WateringCanListener(plugin, wateringCans, null, new MessageService(null));
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void emptyCanFillsCompletelyFromSourceWater() {
        Block source = waterBlock(1, 64, 0);
        player.getInventory().setItemInMainHand(wateringCans.create(TYPE_ID, 0));

        PlayerInteractEvent event = interact(source, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertEquals(CAPACITY, chargesInMainHand());
        assertEquals(Material.AIR, source.getType());
    }

    @Test
    void partiallyFilledCanCompletesItsRemainingCapacity() {
        Block source = waterBlock(1, 64, 0);
        player.getInventory().setItemInMainHand(wateringCans.create(TYPE_ID, 2));

        listener.onPlayerInteract(interact(source, EquipmentSlot.HAND));

        assertEquals(CAPACITY, chargesInMainHand());
        assertEquals(Material.AIR, source.getType());
    }

    @Test
    void fullCanDoesNotChangeTheCanOrConsumeTheSource() {
        Block source = waterBlock(1, 64, 0);
        ItemStack fullCan = wateringCans.create(TYPE_ID, CAPACITY);
        player.getInventory().setItemInMainHand(fullCan.clone());

        PlayerInteractEvent event = interact(source, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertTrue(fullCan.isSimilar(player.getInventory().getItemInMainHand()));
        assertEquals(Material.WATER, source.getType());
    }

    @Test
    void rightClickingGroundNeverPlacesWaterOrConsumesACharge() {
        assertWateringCanClickDoesNotPlaceWater(Material.GRASS_BLOCK);
    }

    @Test
    void rightClickingOtherBlocksNeverPlacesWaterOrConsumesACharge() {
        assertWateringCanClickDoesNotPlaceWater(Material.CHEST);
    }

    @Test
    void protectionDeniedGrowstationInteractionDoesNotConsumeWater() {
        Block flowerPot = player.getWorld().getBlockAt(1, 64, 0);
        flowerPot.setType(Material.FLOWER_POT);
        player.getInventory().setItemInMainHand(wateringCans.create(TYPE_ID, 2));
        PlayerInteractEvent event = interact(flowerPot, EquipmentSlot.HAND);
        event.setCancelled(true);

        listener.onPlayerInteract(event);

        assertEquals(2, chargesInMainHand());
        assertTrue(event.isCancelled());
    }

    @Test
    void mainAndOffHandEventsForOneTickDoNotProcessTwoSources() {
        Block firstSource = waterBlock(1, 64, 0);
        Block secondSource = waterBlock(2, 64, 0);
        player.getInventory().setItemInMainHand(wateringCans.create(TYPE_ID, 0));

        listener.onPlayerInteract(interact(firstSource, EquipmentSlot.HAND));
        PlayerInteractEvent offHandEvent = interact(secondSource, EquipmentSlot.OFF_HAND);
        listener.onPlayerInteract(offHandEvent);

        assertTrue(offHandEvent.isCancelled());
        assertEquals(Material.AIR, firstSource.getType());
        assertEquals(Material.WATER, secondSource.getType());
        assertEquals(CAPACITY, chargesInMainHand());
    }

    private void assertWateringCanClickDoesNotPlaceWater(Material clickedMaterial) {
        Block clicked = player.getWorld().getBlockAt(1, 64, 0);
        clicked.setType(clickedMaterial);
        Block destination = clicked.getRelative(BlockFace.UP);
        player.getInventory().setItemInMainHand(wateringCans.create(TYPE_ID, 2));

        PlayerInteractEvent event = interact(clicked, EquipmentSlot.HAND);
        listener.onPlayerInteract(event);

        assertTrue(event.isCancelled());
        assertEquals(Material.AIR, destination.getType());
        assertEquals(2, chargesInMainHand());
    }

    private Block waterBlock(int x, int y, int z) {
        Block source = player.getWorld().getBlockAt(x, y, z);
        source.setType(Material.WATER);
        return source;
    }

    private PlayerInteractEvent interact(Block clicked, EquipmentSlot hand) {
        ItemStack eventItem = hand == EquipmentSlot.HAND
                ? player.getInventory().getItemInMainHand() : player.getInventory().getItemInOffHand();
        return new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, eventItem, clicked, BlockFace.UP, hand);
    }

    private int chargesInMainHand() {
        return wateringCans.find(player.getInventory().getItemInMainHand()).getCharges(
                player.getInventory().getItemInMainHand());
    }

    private static ItemsAdderWateringCans createWateringCans() throws ReflectiveOperationException {
        NamespacedKey chargesKey = new NamespacedKey("test", "charges");
        NamespacedKey typeKey = new NamespacedKey("test", "watering_can_type");
        WateringCanDefinition definition = new WateringCanDefinition(TYPE_ID, null, CAPACITY, 25, Map.of());
        Map<String, ItemStack> templates = Map.of(
                "empty", new ItemStack(Material.WATER_BUCKET),
                "partial", new ItemStack(Material.WATER_BUCKET),
                "full", new ItemStack(Material.WATER_BUCKET));

        Constructor<ItemsAdderWateringCan> canConstructor = ItemsAdderWateringCan.class.getDeclaredConstructor(
                NamespacedKey.class, NamespacedKey.class, WateringCanDefinition.class, int.class,
                Map.class, Map.class, boolean.class, String.class);
        canConstructor.setAccessible(true);
        ItemsAdderWateringCan wateringCan = canConstructor.newInstance(
                chargesKey, typeKey, definition, 0, templates, Map.of(), true, null);

        Constructor<ItemsAdderWateringCans> cansConstructor = ItemsAdderWateringCans.class.getDeclaredConstructor(
                NamespacedKey.class, NamespacedKey.class, Map.class, Map.class);
        cansConstructor.setAccessible(true);
        return cansConstructor.newInstance(typeKey, chargesKey, Map.of(TYPE_ID, wateringCan), Map.of());
    }
}