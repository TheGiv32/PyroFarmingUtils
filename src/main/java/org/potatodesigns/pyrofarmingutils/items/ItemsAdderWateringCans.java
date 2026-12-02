package org.potatodesigns.pyrofarmingutils.items;

import dev.lone.itemsadder.api.CustomStack;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

public final class ItemsAdderWateringCans {
    private final NamespacedKey typeKey;
    private final NamespacedKey chargesKey;
    private final Map<String, ItemsAdderWateringCan> types;
    private final Map<String, String> itemTypeById;

    private ItemsAdderWateringCans(NamespacedKey typeKey, NamespacedKey chargesKey,
                                   Map<String, ItemsAdderWateringCan> types, Map<String, String> itemTypeById) {
        this.typeKey = typeKey;
        this.chargesKey = chargesKey;
        this.types = Map.copyOf(types);
        this.itemTypeById = Map.copyOf(itemTypeById);
    }

    public static ItemsAdderWateringCans load(JavaPlugin plugin, List<WateringCanDefinition> definitions,
                                               Consumer<String> warning) {
        NamespacedKey chargesKey = new NamespacedKey(plugin, "charges");
        NamespacedKey typeKey = new NamespacedKey(plugin, "watering_can_type");
        Map<String, ItemsAdderWateringCan> types = new LinkedHashMap<>();
        Map<String, String> itemTypeById = new LinkedHashMap<>();
        Set<String> ambiguousItemIds = new HashSet<>();

        for (WateringCanDefinition definition : definitions) {
            if (types.containsKey(definition.id())) {
                throw new IllegalStateException("Duplicate watering can type ID '" + definition.id() + "'.");
            }
            ItemsAdderWateringCan wateringCan = ItemsAdderWateringCan.load(
                    definition, chargesKey, typeKey, warning);
            types.put(definition.id(), wateringCan);
            for (String itemId : wateringCan.getKnownIds()) {
                WateringCanTypeResolver.registerItemsAdderId(
                        itemId, definition.id(), itemTypeById, ambiguousItemIds);
            }
        }
        if (types.isEmpty()) {
            throw new IllegalStateException("At least one watering can type must be configured.");
        }
        return new ItemsAdderWateringCans(typeKey, chargesKey, types, itemTypeById);
    }

    public static boolean areItemsLoaded() {
        return ItemsAdderWateringCan.areItemsLoaded();
    }

    public ItemsAdderWateringCan find(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir()) {
            return null;
        }
        var pdc = itemStack.getPersistentDataContainer();
        var pdcKeys = pdc.getKeys();
        boolean hasStoredType = pdcKeys.contains(typeKey);
        boolean hasStoredCharges = pdcKeys.contains(chargesKey);
        if (hasStoredType || hasStoredCharges) {
            String storedTypeId = pdc.get(typeKey, PersistentDataType.STRING);
            Integer storedCharges = pdc.get(chargesKey, PersistentDataType.INTEGER);
            String resolvedTypeId = WateringCanTypeResolver.resolvePdcTypeId(
                    storedTypeId, storedCharges, types.keySet());
            ItemsAdderWateringCan wateringCan = resolvedTypeId == null ? null : types.get(resolvedTypeId);
            return wateringCan != null && wateringCan.hasValidAppearance(itemStack) ? wateringCan : null;
        }
        CustomStack customStack = CustomStack.byItemStack(itemStack);
        if (customStack == null) {
            return null;
        }
        String registeredId = customStack.getNamespacedID();
        String resolvedTypeId = WateringCanTypeResolver.resolveItemsAdderTypeId(registeredId, itemTypeById);
        return resolvedTypeId == null ? null : types.get(resolvedTypeId);
    }

    public boolean isWateringCan(ItemStack itemStack) {
        return find(itemStack) != null;
    }

    public ItemStack create(String typeId, int charges) {
        ItemsAdderWateringCan wateringCan = types.get(typeId);
        if (wateringCan == null) {
            throw new IllegalArgumentException("Unknown watering can type: " + typeId);
        }
        return wateringCan.withCharges(charges);
    }

}