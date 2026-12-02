package org.potatodesigns.pyrofarmingutils.listener;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryOpenEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.potatodesigns.pyrofarmingutils.items.MenuIconService;

import java.util.HashSet;
import java.util.Set;

public final class SkillMenuIconListener implements Listener {
    private static final NamespacedKey SKILL_ITEM_KEY = new NamespacedKey("pyrofarming", "skillitem");

    private final JavaPlugin plugin;
    private final Set<BukkitTask> pendingTasks = new HashSet<>();
    private MenuIconService icons;

    public SkillMenuIconListener(JavaPlugin plugin, MenuIconService icons) {
        this.plugin = plugin;
        this.icons = icons;
    }

    public void updateIcons(MenuIconService icons) {
        this.icons = icons;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInventoryOpen(InventoryOpenEvent event) {
        Inventory inventory = event.getInventory();
        if (!event.isCancelled() && event.getPlayer() instanceof Player player && isRelevantInventory(inventory)) {
            replaceIcons(inventory, player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onInventoryClick(InventoryClickEvent event) {
        Inventory inventory = event.getView().getTopInventory();
        if (!isRelevantInventory(inventory) || !(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        BukkitTask[] scheduled = new BukkitTask[1];
        scheduled[0] = plugin.getServer().getScheduler().runTask(plugin, () -> {
            pendingTasks.remove(scheduled[0]);
            Inventory currentInventory = player.getOpenInventory().getTopInventory();
            if (isRelevantInventory(currentInventory)) {
                replaceIcons(currentInventory, player);
            }
        });
        pendingTasks.add(scheduled[0]);
    }

    public void close() {
        pendingTasks.forEach(BukkitTask::cancel);
        pendingTasks.clear();
    }

    private boolean isRelevantInventory(Inventory inventory) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || !item.hasItemMeta()) {
                continue;
            }
            if (icons.hasSkillIcons()
                    && item.getItemMeta().getPersistentDataContainer().has(SKILL_ITEM_KEY)) {
                return true;
            }
            if (icons.hasPotentialCodexPlant(item)) {
                return true;
            }
        }
        return false;
    }

    private void replaceIcons(Inventory inventory, Player player) {
        for (int slot = 0; slot < inventory.getSize(); slot++) {
            ItemStack item = inventory.getItem(slot);
            if (item == null || !item.hasItemMeta()) {
                continue;
            }
            ItemStack replacement = item.clone();
            boolean changed = icons.hasSkillIcons()
                    && item.getItemMeta().getPersistentDataContainer().has(SKILL_ITEM_KEY)
                    && icons.replace(replacement);
            if (!changed && icons.hasPotentialCodexPlant(item)) {
                changed = icons.replacePlantLevelRestriction(player, replacement);
            }
            if (changed) {
                inventory.setItem(slot, replacement);
            }
        }
    }
}