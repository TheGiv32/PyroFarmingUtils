package org.potatodesigns.pyrofarmingutils.listener;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Item;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.ItemSpawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;
import org.potatodesigns.pyrofarmingutils.logic.BushFruitIdentity;
import org.potatodesigns.pyrofarmingutils.logic.BushFruitInventoryDiff;

public final class BushFruitReplacementListener implements Listener {
    private final JavaPlugin plugin;
    private final PyroFarming132Adapter pyroFarming;
    private volatile BushFruitReplacementConfiguration configuration;
    private Deque<PendingHarvest> pendingHarvests;

    public BushFruitReplacementListener(JavaPlugin plugin, PyroFarming132Adapter adapter,
                                        BushFruitReplacementConfiguration configuration) {
        this.plugin = plugin;
        this.pyroFarming = adapter;
        this.configuration = configuration;
    }

    void updateConfiguration(BushFruitReplacementConfiguration configuration) {
        this.configuration = Objects.requireNonNull(configuration);
    }

    BushFruitReplacementConfiguration configuration() {
        return configuration;
    }

    public void close() {
        Deque<PendingHarvest> pending = pendingHarvests;
        if (pending != null) {
            pending.clear();
            pendingHarvests = null;
        }
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    public void onBushBreakStart(BlockBreakEvent event) {
        if (!configuration.enabled() || !Bukkit.isPrimaryThread() || !pyroFarming.isBushBlock(event.getBlock())) {
            return;
        }
        PlayerInventory inventory = event.getPlayer().getInventory();
        PendingHarvest pendingHarvest = new PendingHarvest(event, inventoryFruitCounts(inventory));
        if (pendingHarvests == null) {
            pendingHarvests = new ArrayDeque<>();
        }
        pendingHarvests.push(pendingHarvest);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = false)
    public void onBushBreakFinish(BlockBreakEvent event) {
        if (!Bukkit.isPrimaryThread()) {
            return;
        }
        Deque<PendingHarvest> pending = pendingHarvests;
        if (pending == null) {
            return;
        }
        PendingHarvest context = findContext(pending, event);
        if (context == null) {
            if (pending.isEmpty()) {
                pendingHarvests = null;
            }
            return;
        }
        try {
            if (event.isCancelled() || context.replacementApplied) {
                return;
            }
            Map<BushFruitIdentity, Integer> after = inventoryFruitCounts(event.getPlayer().getInventory());
            Optional<BushFruitIdentity> addedFruit = BushFruitInventoryDiff.findSingleAddedFruit(
                    context.inventoryBefore, after);
            if (addedFruit.isEmpty()) {
                return;
            }
            Integer modelData = configuration.modelDataFor(addedFruit.get().harvestId());
            if (modelData != null) {
                context.replacementApplied = replaceInventoryFruit(
                        event.getPlayer(), addedFruit.get(), modelData);
            }
        } finally {
            pending.remove(context);
            if (pending.isEmpty()) {
                pendingHarvests = null;
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFruitDrop(ItemSpawnEvent event) {
        if (!Bukkit.isPrimaryThread()) {
            return;
        }
        Deque<PendingHarvest> pending = pendingHarvests;
        if (pending == null || pending.isEmpty()) {
            if (pending != null) {
                pendingHarvests = null;
            }
            return;
        }
        PendingHarvest context = pending.peek();
        if (context == null || context.replacementApplied || context.event.isCancelled()) {
            return;
        }
        if (!isDropNearHarvestingPlayer(context.event, event.getEntity().getLocation())) {
            return;
        }
        ItemStack fruit = event.getEntity().getItemStack();
        if (fruit.getAmount() != 1) {
            return;
        }
        Optional<BushFruitIdentity> identity = pyroFarming.identifyBushFruit(fruit);
        if (identity.isEmpty()) {
            return;
        }
        Integer modelData = configuration.modelDataFor(identity.get().harvestId());
        if (modelData == null) {
            return;
        }
        try {
            event.getEntity().setItemStack(createPaper(fruit, modelData));
            context.replacementApplied = true;
        } catch (RuntimeException exception) {
            plugin.getLogger().warning("Could not replace a PyroFarming fruit; the original item is kept: "
                    + exception.getMessage());
        }
    }

    static boolean isDropNearHarvestingPlayer(BlockBreakEvent event, Location dropLocation) {
        Location playerLocation = event.getPlayer().getLocation();
        return playerLocation.getWorld() == dropLocation.getWorld()
                && playerLocation.distanceSquared(dropLocation) <= 1.0;
    }

    static PendingHarvest findContext(Deque<PendingHarvest> pending, BlockBreakEvent event) {
        for (PendingHarvest context : pending) {
            if (context.event == event) {
                return context;
            }
        }
        return null;
    }

    private Map<BushFruitIdentity, Integer> inventoryFruitCounts(PlayerInventory inventory) {
        Map<BushFruitIdentity, Integer> counts = new HashMap<>();
        for (ItemStack item : inventory.getStorageContents()) {
            if (item == null || item.getType().isAir()) {
                continue;
            }
            pyroFarming.identifyBushFruit(item)
                    .filter(identity -> configuration.modelDataFor(identity.harvestId()) != null)
                    .ifPresent(identity -> counts.merge(identity, item.getAmount(), Integer::sum));
        }
        return counts;
    }

    private boolean replaceInventoryFruit(Player player, BushFruitIdentity identity, int modelData) {
        PlayerInventory inventory = player.getInventory();
        ItemStack[] contents = inventory.getStorageContents();
        for (int slot = 0; slot < contents.length; slot++) {
            ItemStack item = contents[slot];
            if (item == null || item.getType().isAir()
                    || pyroFarming.identifyBushFruit(item).filter(identity::equals).isEmpty()) {
                continue;
            }
            ItemStack original = item.clone();
            ItemStack harvestedFruit = item.clone();
            harvestedFruit.setAmount(1);
            ItemStack paper;
            try {
                paper = createPaper(harvestedFruit, modelData);
            } catch (RuntimeException exception) {
                plugin.getLogger().warning("Could not transform the PyroFarming fruit; "
                        + "the original item is kept: "
                        + exception.getMessage());
                return false;
            }

            try {
                if (original.getAmount() == 1) {
                    inventory.clear(slot);
                } else {
                    ItemStack reduced = original.clone();
                    reduced.setAmount(original.getAmount() - 1);
                    inventory.setItem(slot, reduced);
                }
                Map<Integer, ItemStack> leftovers = inventory.addItem(paper);
                if (!leftovers.isEmpty()) {
                    ItemStack leftover = leftovers.values().iterator().next();
                    Item droppedPaper = player.getWorld().dropItemNaturally(
                            player.getLocation(), leftover.clone());
                    if (droppedPaper != null && droppedPaper.isValid()) {
                        return true;
                    }
                    inventory.setItem(slot, original);
                    plugin.getLogger().warning("Could not deliver the replacement PAPER; the original fruit is kept.");
                    return false;
                }
                return true;
            } catch (RuntimeException exception) {
                inventory.setItem(slot, original);
                plugin.getLogger().warning("Could not insert the replacement PAPER; the original fruit is kept.");
                return false;
            }
        }
        return false;
    }

    private ItemStack createPaper(ItemStack fruit, int modelData) {
        return createPaper(fruit, modelData, pyroFarming.bushFruitHarvestIdKey(),
                pyroFarming.bushFruitBushIdKey(), pyroFarming.bushFruitHarvestableKey());
    }

    static ItemStack createPaper(ItemStack fruit, int modelData, NamespacedKey harvestIdKey,
                                 NamespacedKey bushIdKey, NamespacedKey harvestableKey) {
        Objects.requireNonNull(fruit, "fruit");
        if (modelData <= 0) {
            throw new IllegalArgumentException("CustomModelData must be positive.");
        }
        try {
            return createPaperFromFruit(fruit, modelData, harvestIdKey, bushIdKey, harvestableKey);
        } catch (FruitTransformationException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new FruitTransformationException("Paper could not prepare the replacement PAPER item.", exception);
        }
    }

    private static ItemStack createPaperFromFruit(ItemStack fruit, int modelData, NamespacedKey harvestIdKey,
                                                   NamespacedKey bushIdKey, NamespacedKey harvestableKey) {
        Objects.requireNonNull(harvestIdKey, "harvestIdKey");
        Objects.requireNonNull(bushIdKey, "bushIdKey");
        Objects.requireNonNull(harvestableKey, "harvestableKey");
        if (fruit.getType() != Material.PLAYER_HEAD) {
            throw new FruitTransformationException("The original item is not a fruit head.");
        }

        var sourcePdc = fruit.getPersistentDataContainer();
        String harvestId = sourcePdc.get(harvestIdKey, PersistentDataType.STRING);
        String bushId = sourcePdc.get(bushIdKey, PersistentDataType.STRING);
        Double harvestable = sourcePdc.get(harvestableKey, PersistentDataType.DOUBLE);
        if (BushFruitIdentity.fromPyroMarkers(harvestId, bushId, harvestable).isEmpty()) {
            throw new FruitTransformationException("The fruit is missing valid PyroFarming PDC markers.");
        }

        var displayName = fruit.getData(DataComponentTypes.CUSTOM_NAME);
        var lore = fruit.getData(DataComponentTypes.LORE);
        ItemStack paper = new ItemStack(Material.PAPER, fruit.getAmount());
        if (displayName != null) {
            paper.setData(DataComponentTypes.CUSTOM_NAME, displayName);
        }
        if (lore != null) {
            paper.setData(DataComponentTypes.LORE, lore);
        }
        paper.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                CustomModelData.customModelData().addFloat(modelData).build());
        if (!paper.editPersistentDataContainer(pdc -> {
            pdc.set(harvestIdKey, PersistentDataType.STRING, harvestId);
            pdc.set(bushIdKey, PersistentDataType.STRING, bushId);
            pdc.set(harvestableKey, PersistentDataType.DOUBLE, harvestable);
        })) {
            throw new FruitTransformationException("Paper no pudo establecer los marcadores PDC del fruto.");
        }

        Set<NamespacedKey> expectedPdcKeys = Set.of(harvestIdKey, bushIdKey, harvestableKey);
        var paperPdc = paper.getPersistentDataContainer();
        var configuredModelData = paper.getData(DataComponentTypes.CUSTOM_MODEL_DATA);
        if (paper.getType() != Material.PAPER || paper.getAmount() != fruit.getAmount()
                || !Objects.equals(displayName, paper.getData(DataComponentTypes.CUSTOM_NAME))
                || !Objects.equals(lore, paper.getData(DataComponentTypes.LORE))
                || !paper.hasData(DataComponentTypes.CUSTOM_MODEL_DATA)
                || configuredModelData == null || !configuredModelData.floats().equals(List.of((float) modelData))
                || paper.hasData(DataComponentTypes.PROFILE)
                || !paperPdc.getKeys().equals(expectedPdcKeys)
                || !Objects.equals(harvestId, paperPdc.get(harvestIdKey, PersistentDataType.STRING))
                || !Objects.equals(bushId, paperPdc.get(bushIdKey, PersistentDataType.STRING))
                || !Objects.equals(harvestable, paperPdc.get(harvestableKey, PersistentDataType.DOUBLE))) {
            throw new FruitTransformationException("The replacement PAPER item did not pass data validation.");
        }
        return paper;
    }

    private static final class FruitTransformationException extends IllegalStateException {
        private FruitTransformationException(String message) {
            super(message);
        }

        private FruitTransformationException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static final class PendingHarvest {
        private final BlockBreakEvent event;
        private final Map<BushFruitIdentity, Integer> inventoryBefore;
        private boolean replacementApplied;

        PendingHarvest(BlockBreakEvent event, Map<BushFruitIdentity, Integer> inventoryBefore) {
            this.event = event;
            this.inventoryBefore = inventoryBefore;
        }
    }
}