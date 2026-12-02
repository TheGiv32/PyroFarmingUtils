package org.potatodesigns.pyrofarmingutils.module;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class MenuIconsModuleLifecycleTest {
    private static final NamespacedKey SKILL_ITEM = new NamespacedKey("pyrofarming", "skillitem");
    private JavaPlugin plugin;
    private Player player;

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
        plugin = MockBukkit.createMockPlugin();
        player = MockBukkit.getMock().addPlayer();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void disabledMenuCustomizationRegistersNoPersistentListener() throws Exception {
        YamlConfiguration yaml = yaml("""
                menu-icons:
                  farm-skills-main:
                    enabled: false
                    coal:
                      material: DIAMOND
                  codex-plants:
                    enabled: false
                """);
        List<String> warnings = new ArrayList<>();
        MenuIconsModule module = MenuIconsModule.prepare(plugin,
                yaml.getConfigurationSection("menu-icons"), warnings::add);
        module.start();

        Inventory menu = inventoryWithSkillCoal();
        player.openInventory(menu);

        assertEquals(Material.COAL, menu.getItem(9).getType());
        assertEquals(List.of(), warnings);
        module.close();
    }

    @Test
    void closingModuleUnregistersItsListenerAndCancelsPendingRefresh() throws Exception {
        YamlConfiguration yaml = yaml("""
                menu-icons:
                  farm-skills-main:
                    enabled: true
                    coal:
                      material: DIAMOND
                  codex-plants:
                    enabled: false
                """);
        MenuIconsModule module = MenuIconsModule.prepare(plugin,
                yaml.getConfigurationSection("menu-icons"), message -> {
                    throw new AssertionError(message);
                });
        module.start();
        Inventory menu = inventoryWithSkillCoal();
        player.openInventory(menu);
        assertEquals(Material.DIAMOND, menu.getItem(9).getType());

        org.bukkit.event.inventory.InventoryClickEvent click = new org.bukkit.event.inventory.InventoryClickEvent(
                player.getOpenInventory(), org.bukkit.event.inventory.InventoryType.SlotType.CONTAINER, 9,
                org.bukkit.event.inventory.ClickType.LEFT, org.bukkit.event.inventory.InventoryAction.PICKUP_ALL);
        Bukkit.getPluginManager().callEvent(click);
        menu.setItem(9, skillCoal());
        module.close();
        MockBukkit.getMock().getScheduler().performOneTick();

        assertEquals(Material.COAL, menu.getItem(9).getType());
        Inventory afterClose = inventoryWithSkillCoal();
        player.openInventory(afterClose);
        assertEquals(Material.COAL, afterClose.getItem(9).getType());
    }

    private static Inventory inventoryWithSkillCoal() {
        Inventory inventory = Bukkit.createInventory(null, 54, "Skills");
        inventory.setItem(9, skillCoal());
        return inventory;
    }

    private static ItemStack skillCoal() {
        ItemStack item = new ItemStack(Material.COAL);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(SKILL_ITEM, PersistentDataType.STRING, "upgrade"));
        return item;
    }

    private static YamlConfiguration yaml(String contents) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.loadFromString(contents);
        return yaml;
    }
}