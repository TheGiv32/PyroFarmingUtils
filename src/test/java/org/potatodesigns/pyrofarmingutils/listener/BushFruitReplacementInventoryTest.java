package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;
import org.potatodesigns.pyrofarmingutils.logic.BushFruitIdentity;

class BushFruitReplacementInventoryTest {
    private static final NamespacedKey HARVEST_ID = new NamespacedKey("pyrofarming", "harvestid");
    private static final NamespacedKey BUSH_ID = new NamespacedKey("pyrofarming", "bushid");
    private static final NamespacedKey HARVESTABLE = new NamespacedKey("pyrofarming", "bushharvestable");
    private static final BushFruitIdentity IDENTITY = new BushFruitIdentity("blueberry", "blueberry_bush_7", 37.25D);
    private static final int MODEL_DATA = 1201;

    private JavaPlugin plugin;
    private org.bukkit.entity.Player player;
    private BushFruitReplacementListener listener;

    @BeforeEach
    void startServer() throws ReflectiveOperationException {
        MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        player = MockBukkit.getMock().addPlayer();
        listener = new BushFruitReplacementListener(plugin, adapterWithFruitKeys(),
                new BushFruitReplacementConfiguration(true, java.util.Map.of("blueberry", MODEL_DATA)));
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void singleFruitCombinesWithAnExistingCompatibleStack() throws ReflectiveOperationException {
        ItemStack fruit = fruit(1);
        ItemStack existingPaper = paper(fruit);
        player.getInventory().setItem(0, existingPaper);
        player.getInventory().setItem(1, fruit);

        assertTrue(replaceInventoryFruit());

        assertEquals(2, player.getInventory().getItem(0).getAmount());
        assertFalse(hasFruitAt(1));
        assertEquals(2, countInventory(Material.PAPER));
        assertEquals(0, countInventory(Material.PLAYER_HEAD));
        assertEquals(0, countWorldDrops(Material.PAPER));
    }

    @Test
    void singleFruitWithoutCompatibleStackIsInsertedIntoTheFreedSlot() throws ReflectiveOperationException {
        player.getInventory().setItem(1, fruit(1));

        assertTrue(replaceInventoryFruit());

        assertEquals(1, countInventory(Material.PAPER));
        assertEquals(0, countInventory(Material.PLAYER_HEAD));
        assertEquals(0, countWorldDrops(Material.PAPER));
    }

    @Test
    void multiCountFruitIsReducedByOneAndReplacedByOnePaper() throws ReflectiveOperationException {
        player.getInventory().setItem(1, fruit(3));

        assertTrue(replaceInventoryFruit());

        assertEquals(2, countInventory(Material.PLAYER_HEAD));
        assertEquals(1, countInventory(Material.PAPER));
        assertEquals(3, countInventory(Material.PLAYER_HEAD) + countInventory(Material.PAPER));
        assertEquals(0, countWorldDrops(Material.PAPER));
    }

    @Test
    void fullInventoryDropsTheLeftoverReplacementWithoutRemovingTheRemainingFruit()
            throws ReflectiveOperationException {
        fillInventoryWith(Material.STONE);
        player.getInventory().setItem(0, fruit(3));

        assertTrue(replaceInventoryFruit());

        assertEquals(2, player.getInventory().getItem(0).getAmount());
        assertEquals(0, countInventory(Material.PAPER));
        assertEquals(1, countWorldDrops(Material.PAPER));
        assertEquals(3, countInventory(Material.PLAYER_HEAD) + countInventory(Material.PAPER)
                + countWorldDrops(Material.PAPER));
    }

    @Test
    void replacementConservesHarvestedUnitsAtAFullCompatibleStackBoundary() throws ReflectiveOperationException {
        fillInventoryWith(Material.STONE);
        ItemStack fruit = fruit(2);
        ItemStack nearlyFullPaper = paper(fruit);
        nearlyFullPaper.setAmount(63);
        player.getInventory().setItem(0, nearlyFullPaper);
        player.getInventory().setItem(1, fruit);

        assertTrue(replaceInventoryFruit());

        assertEquals(64, player.getInventory().getItem(0).getAmount());
        assertEquals(1, player.getInventory().getItem(1).getAmount());
        assertEquals(2, countInventory(Material.PLAYER_HEAD) + countInventory(Material.PAPER) - 63);
        assertEquals(0, countWorldDrops(Material.PAPER));
    }

    private boolean replaceInventoryFruit() throws ReflectiveOperationException {
        Method method = BushFruitReplacementListener.class.getDeclaredMethod(
                "replaceInventoryFruit", org.bukkit.entity.Player.class, BushFruitIdentity.class, int.class);
        method.setAccessible(true);
        return (boolean) method.invoke(listener, player, IDENTITY, MODEL_DATA);
    }

    private boolean hasFruitAt(int slot) {
        ItemStack item = player.getInventory().getItem(slot);
        return item != null && item.getType() == Material.PLAYER_HEAD;
    }

    private int countInventory(Material material) {
        int count = 0;
        for (ItemStack item : player.getInventory().getContents()) {
            if (item != null && item.getType() == material) {
                count += item.getAmount();
            }
        }
        return count;
    }

    private int countWorldDrops(Material material) {
        int count = 0;
        for (Item item : player.getWorld().getEntitiesByClass(Item.class)) {
            if (item.getItemStack().getType() == material) {
                count += item.getItemStack().getAmount();
            }
        }
        return count;
    }

    private void fillInventoryWith(Material material) {
        for (int slot = 0; slot < player.getInventory().getSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(material, material.getMaxStackSize()));
        }
    }

    private static ItemStack fruit(int amount) {
        ItemStack fruit = new ItemStack(Material.PLAYER_HEAD, amount);
        fruit.editPersistentDataContainer(pdc -> {
            pdc.set(HARVEST_ID, PersistentDataType.STRING, IDENTITY.harvestId());
            pdc.set(BUSH_ID, PersistentDataType.STRING, IDENTITY.bushId());
            pdc.set(HARVESTABLE, PersistentDataType.DOUBLE, IDENTITY.harvestValue());
        });
        return fruit;
    }

    private static ItemStack paper(ItemStack fruit) {
        return BushFruitReplacementListener.createPaper(fruit, MODEL_DATA, HARVEST_ID, BUSH_ID, HARVESTABLE);
    }

    private static PyroFarming132Adapter adapterWithFruitKeys() throws ReflectiveOperationException {
        Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
        Field unsafeField = unsafeClass.getDeclaredField("theUnsafe");
        unsafeField.setAccessible(true);
        Object unsafe = unsafeField.get(null);
        PyroFarming132Adapter adapter = (PyroFarming132Adapter) unsafeClass
                .getMethod("allocateInstance", Class.class).invoke(unsafe, PyroFarming132Adapter.class);
        setField(adapter, "bushFruitIdKey", HARVEST_ID);
        setField(adapter, "bushFruitBushKey", BUSH_ID);
        setField(adapter, "bushFruitValueKey", HARVESTABLE);
        return adapter;
    }

    private static void setField(Object instance, String name, Object value) throws ReflectiveOperationException {
        Field field = PyroFarming132Adapter.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(instance, value);
    }
}