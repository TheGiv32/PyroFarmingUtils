package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.potatodesigns.pyrofarmingutils.items.MenuIconConfiguration;
import org.potatodesigns.pyrofarmingutils.items.MenuIconService;
import org.potatodesigns.pyrofarmingutils.items.SkillMenuIconState;

class SkillMenuIconListenerTest {
    private static final NamespacedKey SKILL_ITEM = new NamespacedKey("pyrofarming", "skillitem");
    private static final NamespacedKey PLANT_ID = new NamespacedKey("pyrofarming", "plantid");

    private JavaPlugin plugin;
    private org.bukkit.entity.Player player;
    private SkillMenuIconListener listener;

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        player = MockBukkit.getMock().addPlayer();
        MenuIconConfiguration configuration = new MenuIconConfiguration(true,
                java.util.Map.of(SkillMenuIconState.COAL,
                        new MenuIconConfiguration.IconDefinition(null, Material.DIAMOND, 1201)));
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null);
        listener = new SkillMenuIconListener(plugin, service);
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void openingTransformsOnlySkillIconsAndKeepsTheirPdc() {
        Inventory menu = skillsMenu();
        ItemStack unrelatedCoal = new ItemStack(Material.COAL);
        menu.setItem(10, unrelatedCoal);
        InventoryView view = player.openInventory(menu);

        listener.onInventoryOpen(new org.bukkit.event.inventory.InventoryOpenEvent(view));

        assertEquals(Material.DIAMOND, menu.getItem(9).getType());
        assertEquals(1201, menu.getItem(9).getItemMeta().getCustomModelData());
        assertEquals("upgrade", menu.getItem(9).getItemMeta().getPersistentDataContainer()
                .get(SKILL_ITEM, PersistentDataType.STRING));
        assertEquals(Material.COAL, menu.getItem(10).getType());
    }

    @Test
    void clickRefreshesReplacedSlotsAndDoesNotCancelOrReplaceMenuActions() {
        Inventory originalMenu = skillsMenu();
        InventoryView originalView = player.openInventory(originalMenu);
        listener.onInventoryOpen(new org.bukkit.event.inventory.InventoryOpenEvent(originalView));
        Inventory nextPage = Bukkit.createInventory(null, 54, "Skills");
        InventoryClickEvent click = new InventoryClickEvent(player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, 9, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        listener.onInventoryClick(click);

        nextPage.setItem(9, skillIcon(Material.COAL));
        player.openInventory(nextPage);
        MockBukkit.getMock().getScheduler().performOneTick();

        assertFalse(click.isCancelled());
        assertNotSame(originalMenu, nextPage);
        assertEquals(Material.DIAMOND, nextPage.getItem(9).getType());
        assertEquals("upgrade", nextPage.getItem(9).getItemMeta().getPersistentDataContainer()
                .get(SKILL_ITEM, PersistentDataType.STRING));

        nextPage.setItem(9, skillIcon(Material.COAL));
        InventoryClickEvent updateClick = new InventoryClickEvent(player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, 9, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        listener.onInventoryClick(updateClick);
        MockBukkit.getMock().getScheduler().performOneTick();

        assertFalse(updateClick.isCancelled());
        assertEquals(Material.DIAMOND, nextPage.getItem(9).getType());
    }

    @Test
    void codexBarrierIsReplacedOnOpenAndAfterOneTickFollowingPlantMenuClick() {
        MenuIconConfiguration configuration = new MenuIconConfiguration(false, java.util.Map.of(), true,
                new MenuIconConfiguration.IconDefinition(null, Material.DIAMOND, 1206));
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null, (viewer, item) -> item.getType() == Material.BARRIER
                && viewer.getLevel() < 5
                && "locked-plant".equals(item.getItemMeta().getPersistentDataContainer()
                .get(PLANT_ID, PersistentDataType.STRING)));
        listener.updateIcons(service);
        player.setLevel(2);
        Inventory codex = Bukkit.createInventory(null, 54, "Codex");
        codex.setItem(9, plantBarrier());
        InventoryView view = player.openInventory(codex);

        listener.onInventoryOpen(new org.bukkit.event.inventory.InventoryOpenEvent(view));

        assertEquals(Material.DIAMOND, codex.getItem(9).getType());
        assertEquals(1206, codex.getItem(9).getItemMeta().getCustomModelData());
        assertEquals("locked-plant", codex.getItem(9).getItemMeta().getPersistentDataContainer()
                .get(PLANT_ID, PersistentDataType.STRING));

        codex.setItem(9, plantBarrier());
        InventoryClickEvent click = new InventoryClickEvent(player.getOpenInventory(),
                InventoryType.SlotType.CONTAINER, 9, ClickType.LEFT, InventoryAction.PICKUP_ALL);
        listener.onInventoryClick(click);
        MockBukkit.getMock().getScheduler().performOneTick();

        assertFalse(click.isCancelled());
        assertEquals(Material.DIAMOND, codex.getItem(9).getType());
    }

    private static Inventory skillsMenu() {
        Inventory inventory = Bukkit.createInventory(null, 54, "Skills");
        inventory.setItem(9, skillIcon(Material.COAL));
        return inventory;
    }

    private static ItemStack skillIcon(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(SKILL_ITEM, PersistentDataType.STRING, "upgrade"));
        return item;
    }

    private static ItemStack plantBarrier() {
        ItemStack item = new ItemStack(Material.BARRIER);
        item.editMeta(meta -> meta.getPersistentDataContainer()
                .set(PLANT_ID, PersistentDataType.STRING, "locked-plant"));
        return item;
    }
}