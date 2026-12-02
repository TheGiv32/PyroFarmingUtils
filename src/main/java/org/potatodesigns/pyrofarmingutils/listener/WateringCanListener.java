package org.potatodesigns.pyrofarmingutils.listener;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerBucketFillEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;
import org.potatodesigns.pyrofarmingutils.effects.WateringCanEffects;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.items.ItemsAdderWateringCan;
import org.potatodesigns.pyrofarmingutils.items.ItemsAdderWateringCans;
import org.potatodesigns.pyrofarmingutils.logic.WaterCollection;
import org.potatodesigns.pyrofarmingutils.logic.WateringCanState;
import org.potatodesigns.pyrofarmingutils.logic.WaterTransfer;
import org.potatodesigns.pyrofarmingutils.message.MessageService;

public final class WateringCanListener implements Listener {
    private final JavaPlugin plugin;
    private final ItemsAdderWateringCans wateringCans;
    private final PyroFarming132Adapter pyroFarming;
    private MessageService messages;
    private final WateringCanEffects effects = new WateringCanEffects();
    private final Set<UUID> interactionsThisTick = new HashSet<>();
    private final Set<BukkitTask> pendingTasks = new HashSet<>();
    private boolean loggedAdapterFailure;

    public WateringCanListener(JavaPlugin plugin, ItemsAdderWateringCans wateringCans,
                               PyroFarming132Adapter pyroFarming, MessageService messages) {
        this.plugin = plugin;
        this.wateringCans = wateringCans;
        this.pyroFarming = pyroFarming;
        this.messages = messages;
    }

    public void updateMessages(MessageService messages) {
        this.messages = messages;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onPlayerInteract(PlayerInteractEvent event) {
        Block clicked = event.getClickedBlock();
        if (!Bukkit.isPrimaryThread()) {
            return;
        }
        boolean rightClickBlock = event.getAction() == Action.RIGHT_CLICK_BLOCK;
        boolean rightClickAir = event.getAction() == Action.RIGHT_CLICK_AIR;
        if ((!rightClickBlock && !rightClickAir) || (rightClickBlock && clicked == null)) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack heldItem = player.getInventory().getItemInMainHand();
        ItemsAdderWateringCan wateringCan = wateringCans.find(heldItem);
        if (wateringCan == null) {
            return;
        }
        UUID playerId = player.getUniqueId();
        if (!interactionsThisTick.add(playerId)) {
            event.setCancelled(true);
            denyVanillaUse(event);
            return;
        }
        BukkitTask[] scheduled = new BukkitTask[1];
        scheduled[0] = Bukkit.getScheduler().runTask(plugin, () -> {
            interactionsThisTick.remove(playerId);
            pendingTasks.remove(scheduled[0]);
        });
        pendingTasks.add(scheduled[0]);

        if (event.isCancelled()) {
            return;
        }
        if (event.useItemInHand() == Event.Result.DENY
                || (rightClickBlock && event.useInteractedBlock() == Event.Result.DENY)) {
            return;
        }

        if (heldItem.getAmount() == 1) {
            ItemStack synchronizedItem = wateringCan.synchronizeVisualState(heldItem);
            if (synchronizedItem != heldItem) {
                player.getInventory().setItemInMainHand(synchronizedItem);
                heldItem = synchronizedItem;
            }
        }

        Block target = WaterSourceDetector.findSourceAlongSight(player, clicked);
        if (rightClickAir) {
            event.setCancelled(true);
            denyVanillaUse(event);
            if (WaterSourceDetector.isWaterSource(target)) {
                collectWater(player, target, heldItem, wateringCan);
            }
            return;
        }

        if (WaterSourceDetector.isWaterSource(target)) {
            event.setCancelled(true);
            denyVanillaUse(event);
            collectWater(player, target, heldItem, wateringCan);
            return;
        }
        if (!isGrowstationMaterial(clicked.getType())) {
            event.setCancelled(true);
            denyVanillaUse(event);
            return;
        }

        event.setCancelled(true);
        denyVanillaUse(event);
        try {
            var station = pyroFarming.findStation(clicked.getLocation());
            if (station.isEmpty()) {
                return;
            }
            waterStation(player, heldItem, wateringCan, station.get(), clicked.getLocation());
        } catch (IllegalStateException | LinkageError exception) {
            if (!loggedAdapterFailure) {
                loggedAdapterFailure = true;
                plugin.getLogger().severe("The PyroFarming adapter failed; the item was not modified: "
                        + exception.getMessage());
            }
        }
    }

    public void close() {
        pendingTasks.forEach(BukkitTask::cancel);
        pendingTasks.clear();
        interactionsThisTick.clear();
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onWateringCanItemDamage(PlayerItemDamageEvent event) {
        if (wateringCans.isWateringCan(event.getItem())) {
            event.setCancelled(true);
        }
    }


    private void collectWater(Player player, Block source, ItemStack heldItem, ItemsAdderWateringCan wateringCan) {
        if (!requireSingleItem(player)) {
            return;
        }
        int current = wateringCan.getCharges(heldItem);
        int capacity = wateringCan.getCapacity();
        if (current >= capacity) {
            messages.send(player, "interactions.collect-water.full-can");
            return;
        }
        if (!WaterCollection.canCollect(current, capacity, WaterSourceDetector.isWaterSource(source), true)) {
            return;
        }

        ItemStack originalItem = heldItem.clone();
        int collectedCharges = WaterCollection.chargesAfterCollection(current, capacity, true);
        ItemStack updatedItem;
        try {
            updatedItem = wateringCan.withCharges(collectedCharges);
        } catch (RuntimeException | LinkageError exception) {
            logCollectionFailure(player, exception);
            return;
        }

        // WorldGuard resolves the affected block from the clicked block and face.
        PlayerBucketFillEvent bucketFillEvent = new PlayerBucketFillEvent(player, source,
                source.getRelative(BlockFace.DOWN), BlockFace.UP, heldItem.getType(), heldItem.clone(),
                EquipmentSlot.HAND);
        try {
            Bukkit.getPluginManager().callEvent(bucketFillEvent);
        } catch (RuntimeException | LinkageError exception) {
            logCollectionFailure(player, exception);
            return;
        }
        if (!WaterCollection.canCollect(current, capacity,
                WaterSourceDetector.isWaterSource(source), !bucketFillEvent.isCancelled())
                || !isUnchangedWateringCan(player, originalItem, current, wateringCan)) {
            return;
        }

        BlockState sourceState = source.getState();
        try {
            source.setType(Material.AIR, true);
            if (source.getType() != Material.AIR) {
                throw new IllegalStateException("The water source did not become AIR.");
            }
            player.getInventory().setItemInMainHand(updatedItem);
            ItemStack resultingItem = player.getInventory().getItemInMainHand();
            ItemsAdderWateringCan resultingType = wateringCans.find(resultingItem);
            if (resultingItem == null || resultingItem.getAmount() != 1 || resultingType != wateringCan
                    || wateringCan.getCharges(resultingItem) != collectedCharges
                    || !resultingItem.isSimilar(updatedItem)) {
                throw new IllegalStateException("Could not confirm the watering can update.");
            }
        } catch (RuntimeException | LinkageError exception) {
            rollbackCollection(sourceState, player, originalItem, exception);
            return;
        }

        effects.collectionCompleted(true, blockCenter(source));
        messages.send(player, "interactions.collect-water.success", "charges", Integer.toString(collectedCharges),
                "capacity", Integer.toString(capacity));
    }

    private boolean isUnchangedWateringCan(Player player, ItemStack originalItem, int charges,
                                           ItemsAdderWateringCan wateringCan) {
        ItemStack currentItem = player.getInventory().getItemInMainHand();
        return currentItem != null && currentItem.getAmount() == 1
                && wateringCans.find(currentItem) == wateringCan
                && wateringCan.getCharges(currentItem) == charges
                && currentItem.isSimilar(originalItem);
    }

    private void rollbackCollection(BlockState sourceState, Player player, ItemStack originalItem,
                                    Throwable failure) {
        try {
            if (!sourceState.update(true, false)) {
                throw new IllegalStateException("Could not restore the water source.");
            }
        } catch (RuntimeException | LinkageError rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
        try {
            player.getInventory().setItemInMainHand(originalItem);
        } catch (RuntimeException | LinkageError rollbackFailure) {
            failure.addSuppressed(rollbackFailure);
        }
        logCollectionFailure(player, failure);
    }

    private void logCollectionFailure(Player player, Throwable failure) {
        plugin.getLogger().log(Level.SEVERE,
                "Could not complete water collection for " + player.getName() + "; rollback was attempted.",
                failure);
    }

    private void waterStation(Player player, ItemStack heldItem, ItemsAdderWateringCan wateringCan,
                              PyroFarming132Adapter.Station station, Location stationLocation) {
        if (!requireSingleItem(player)) {
            return;
        }
        int charges = wateringCan.getCharges(heldItem);
        if (charges <= 0) {
            messages.send(player, "interactions.water-station.empty-can");
            return;
        }

        int currentWater = pyroFarming.getWater(station);
        int capacity = pyroFarming.getCapacity(station);
        if (currentWater >= capacity) {
            messages.send(player, "interactions.water-station.full-station");
            return;
        }

        WaterTransfer.Result transfer = pyroFarming.planTransfer(
                player, station, wateringCan.getWaterPerCharge(), currentWater, capacity);
        if (transfer.transferred() <= 0) {
            return;
        }

        ItemStack updated = wateringCan.withCharges(
                WateringCanState.afterTransfer(charges, wateringCan.getCapacity(), transfer.transferred()));
        pyroFarming.setWater(station, transfer.newWater());
        player.getInventory().setItemInMainHand(updated);
        effects.stationWatered(true, blockCenter(stationLocation));
        messages.send(player, "interactions.water-station.success", "water", Integer.toString(transfer.newWater()),
                "capacity", Integer.toString(capacity));
    }

    private static Location blockCenter(Block block) {
        return blockCenter(block.getLocation());
    }

    private static Location blockCenter(Location location) {
        return location.add(0.5, 0.5, 0.5);
    }

    private boolean requireSingleItem(Player player) {
        if (player.getInventory().getItemInMainHand().getAmount() == 1) {
            return true;
        }
        messages.send(player, "interactions.single-item.stacked-can");
        return false;
    }


    private static boolean isGrowstationMaterial(Material material) {
        return material == Material.FLOWER_POT || material.name().contains("POTTED");
    }

    private static void denyVanillaUse(PlayerInteractEvent event) {
        event.setUseInteractedBlock(Event.Result.DENY);
        event.setUseItemInHand(Event.Result.DENY);
    }
}