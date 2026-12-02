package org.potatodesigns.pyrofarmingutils.items;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.potatodesigns.pyrofarmingutils.logic.WateringCanState;

public final class ItemsAdderWateringCan {
    private final NamespacedKey chargesKey;
    private final NamespacedKey typeKey;
    private final String typeId;
    private final int capacity;
    private final int waterPerCharge;
    private final int maximumCustomDurability;
    private final Map<String, ItemStack> visualTemplates;
    private final Map<String, String> visualIds;
    private final Set<String> knownIds;
    private final boolean hasVanillaFallback;

    private ItemsAdderWateringCan(NamespacedKey chargesKey, NamespacedKey typeKey, WateringCanDefinition definition,
                                  int maximumCustomDurability, Map<String, ItemStack> visualTemplates,
                                  Map<String, String> visualIds, boolean hasVanillaFallback, String primaryId) {
        this.chargesKey = chargesKey;
        this.typeKey = typeKey;
        typeId = definition.id();
        capacity = definition.capacity();
        waterPerCharge = definition.waterPerCharge();
        this.maximumCustomDurability = maximumCustomDurability;
        this.visualTemplates = Map.copyOf(visualTemplates);
        this.visualIds = Map.copyOf(visualIds);
        Set<String> ids = new LinkedHashSet<>(visualIds.values());
        if (primaryId != null) {
            ids.add(primaryId);
        }
        knownIds = Set.copyOf(ids);
        this.hasVanillaFallback = hasVanillaFallback;
    }

    public static boolean areItemsLoaded() {
        return ItemsAdder.areItemsLoaded();
    }

    public static ItemsAdderWateringCan load(WateringCanDefinition definition,
                                             NamespacedKey chargesKey, NamespacedKey typeKey,
                                             Consumer<String> warning) {
        ValidItem base = loadItemsAdderItem(definition.itemId(), "primary item", null, null,
                definition.id(), warning);
        if (base == null) {
            warning.accept("Watering can '" + definition.id()
                    + "' will use WATER_BUCKET for all visual states.");
            return vanillaFallback(definition, chargesKey, typeKey);
        }
        if (!isRecognizedAfterPdc(base, definition, chargesKey, typeKey)) {
            warning.accept("ItemsAdder no longer recognizes " + base.id()
                    + " after adding PDC; watering can '" + definition.id()
                    + "' will use WATER_BUCKET for all visual states.");
            return vanillaFallback(definition, chargesKey, typeKey);
        }

        Map<String, ItemStack> visualTemplates = new LinkedHashMap<>();
        Map<String, String> visualIds = new LinkedHashMap<>();
        for (String state : WateringCanState.VISUAL_STATES) {
            String configuredId = definition.visualVariants().get(state);
            ValidItem visual = configuredId == null ? base : loadItemsAdderItem(configuredId,
                    "variant " + state, base.stack().getType(), base.maximumDurability(), definition.id(), warning);
            if (visual == null) {
                warning.accept("Watering can '" + definition.id() + "' will use primary item " + base.id()
                        + " for state '" + state + "'.");
                visual = base;
            } else if (!isRecognizedAfterPdc(visual, definition, chargesKey, typeKey)) {
                warning.accept("ItemsAdder does not recognize " + visual.id() + " after adding PDC; watering can '"
                        + definition.id() + "' will use its primary item for state '" + state + "'.");
                visual = base;
            }
            visualTemplates.put(state, visual.stack());
            visualIds.put(state, visual.id());
        }
        return new ItemsAdderWateringCan(chargesKey, typeKey, definition,
                base.maximumDurability(), visualTemplates, visualIds, false, base.id());
    }

    private static ItemsAdderWateringCan vanillaFallback(WateringCanDefinition definition,
                                                          NamespacedKey chargesKey, NamespacedKey typeKey) {
        Map<String, ItemStack> templates = new LinkedHashMap<>();
        for (String state : WateringCanState.VISUAL_STATES) {
            templates.put(state, withMaxStackSizeOne(new ItemStack(Material.WATER_BUCKET)));
        }
        return new ItemsAdderWateringCan(chargesKey, typeKey, definition, 0, templates, Map.of(), true, null);
    }

    public int getCharges(ItemStack itemStack) {
        Integer stored = itemStack.getPersistentDataContainer().get(chargesKey, PersistentDataType.INTEGER);
        return WateringCanState.normalize(stored == null ? 0 : stored, capacity);
    }

    public int getCapacity() {
        return capacity;
    }

    public int getWaterPerCharge() {
        return waterPerCharge;
    }

    public Set<String> getKnownIds() {
        return knownIds;
    }

    public boolean hasValidAppearance(ItemStack itemStack) {
        if (itemStack == null || itemStack.getType().isAir()) {
            return false;
        }
        if (hasVanillaFallback && itemStack.getType() == Material.WATER_BUCKET) {
            return true;
        }
        CustomStack customStack = CustomStack.byItemStack(itemStack);
        return customStack != null && knownIds.contains(customStack.getNamespacedID());
    }


    public ItemStack synchronizeVisualState(ItemStack itemStack) {
        int charges = getCharges(itemStack);
        if (isVisualStateSynchronized(itemStack, charges)) {
            return itemStack;
        }
        return withCharges(charges);
    }


    public ItemStack withCharges(int charges) {
        int normalized = WateringCanState.normalize(charges, capacity);
        String state = WateringCanState.visualVariantForCharges(normalized, capacity);
        String id = visualIds.get(state);
        ItemStack result = visualTemplates.get(state).clone();
        result.setAmount(1);
        int visualDurability = 0;
        if (id != null) {
            visualDurability = WateringCanState.durabilityForCharges(
                    normalized, capacity, maximumCustomDurability);
            result = ItemsAdder.setCustomItemDurability(result, visualDurability);
            if (result == null) {
                throw new IllegalStateException("ItemsAdder could not update visual durability for " + id + ".");
            }
        }
        ItemMeta meta = result.getItemMeta();
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(chargesKey, PersistentDataType.INTEGER, normalized);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, typeId);
        result.setItemMeta(meta);
        if (id != null && ItemsAdder.getCustomItemDurability(result) != visualDurability) {
            throw new IllegalStateException("ItemsAdder did not preserve visual durability for " + id + ".");
        }
        if (id != null && !verifyItemsAdderRecognition(id, result)) {
            throw new IllegalStateException("ItemsAdder no longer recognizes variant " + id
                    + " after adding charge PDC.");
        }
        return result;
    }

    private boolean isVisualStateSynchronized(ItemStack itemStack, int charges) {
        String state = WateringCanState.visualVariantForCharges(charges, capacity);
        String expectedId = visualIds.get(state);
        boolean correctAppearance;
        if (expectedId == null) {
            correctAppearance = hasVanillaFallback && itemStack.getType() == Material.WATER_BUCKET;
        } else {
            CustomStack customStack = CustomStack.byItemStack(itemStack);
            correctAppearance = customStack != null && expectedId.equals(customStack.getNamespacedID())
                    && ItemsAdder.getCustomItemDurability(itemStack)
                    == WateringCanState.durabilityForCharges(charges, capacity, maximumCustomDurability);
        }
        var pdc = itemStack.getPersistentDataContainer();
        Integer storedCharges = pdc.get(chargesKey, PersistentDataType.INTEGER);
        String storedTypeId = pdc.get(typeKey, PersistentDataType.STRING);
        return correctAppearance
                && storedCharges != null
                && storedCharges == charges
                && typeId.equals(storedTypeId);
    }

    private static boolean verifyItemsAdderRecognition(String expectedId, ItemStack itemStack) {
        CustomStack recognized = CustomStack.byItemStack(itemStack);
        return recognized != null && expectedId.equals(recognized.getNamespacedID());
    }

    private static boolean isRecognizedAfterPdc(ValidItem item, WateringCanDefinition definition,
                                                NamespacedKey chargesKey, NamespacedKey typeKey) {
        ItemStack candidate = item.stack().clone();
        ItemMeta meta = candidate.getItemMeta();
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(chargesKey, PersistentDataType.INTEGER, 0);
        meta.getPersistentDataContainer().set(typeKey, PersistentDataType.STRING, definition.id());
        candidate.setItemMeta(meta);
        return verifyItemsAdderRecognition(item.id(), candidate);
    }

    private static ValidItem loadItemsAdderItem(String id, String label, Material expectedMaterial,
                                                Integer expectedMaximumDurability, String typeId,
                                                Consumer<String> warning) {
        if (!WateringCanDefinition.isValidItemId(id)) {
            warning.accept("Watering can '" + typeId + "' has no valid ItemsAdder ID for " + label
                    + "; the visual fallback will be used.");
            return null;
        }
        try {
            CustomStack customStack = CustomStack.getInstance(id);
            if (customStack == null) {
                warning.accept("ItemsAdder has no registered item " + id + " (" + label + ") for watering can '"
                        + typeId + "'; the corresponding fallback will be used.");
                return null;
            }
            String registeredId = customStack.getNamespacedID();
            ItemStack itemStack = customStack.getItemStack();
            if (itemStack == null || itemStack.getType().isAir() || itemStack.getType() == Material.WATER_BUCKET) {
                warning.accept("ItemsAdder item " + registeredId + " is invalid for watering can '"
                        + typeId + "' (empty material or WATER_BUCKET); the corresponding fallback will be used.");
                return null;
            }
            int maximumDurability = ItemsAdder.getCustomItemMaxDurability(itemStack);
            if (!WateringCanState.hasRequiredCustomDurability(maximumDurability)
                    || ItemsAdder.getCustomItemDurability(itemStack) != WateringCanState.REQUIRED_CUSTOM_DURABILITY) {
                warning.accept("ItemsAdder item " + registeredId
                        + " must have max_custom_durability and custom_durability both set to 100;"
                        + " the corresponding fallback will be used.");
                return null;
            }
            if (expectedMaterial != null && expectedMaterial != itemStack.getType()) {
                warning.accept("Variant " + registeredId + " for watering can '" + typeId
                        + "' uses a different material from the primary item; the primary item will be used.");
                return null;
            }
            if (expectedMaximumDurability != null && expectedMaximumDurability != maximumDurability) {
                warning.accept("Variant " + registeredId + " for watering can '" + typeId
                        + "' has a different maximum durability; the primary item will be used.");
                return null;
            }
            return new ValidItem(registeredId, withMaxStackSizeOne(itemStack), maximumDurability);
        } catch (RuntimeException | LinkageError exception) {
            warning.accept("Could not validate ItemsAdder item " + id + " (" + label + ") for watering can '"
                    + typeId + "': " + exception.getMessage() + "; the corresponding fallback will be used.");
            return null;
        }
    }

    private static ItemStack withMaxStackSizeOne(ItemStack source) {
        ItemStack copy = source.clone();
        copy.setAmount(1);
        ItemMeta meta = copy.getItemMeta();
        meta.setMaxStackSize(1);
        copy.setItemMeta(meta);
        return copy;
    }

    private record ValidItem(String id, ItemStack stack, int maximumDurability) {
    }

}