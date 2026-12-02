package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.CustomModelData;
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers;
import io.papermc.paper.datacomponent.item.ItemEnchantments;
import io.papermc.paper.datacomponent.item.ItemLore;
import io.papermc.paper.datacomponent.item.ResolvableProfile;
import io.papermc.paper.registry.RegistryAccess;
import io.papermc.paper.registry.RegistryKey;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.inventory.EquipmentSlotGroup;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class BushFruitItemTransformationTest {
    private static final NamespacedKey HARVEST_ID = new NamespacedKey("pyrofarming", "harvestid");
    private static final NamespacedKey BUSH_ID = new NamespacedKey("pyrofarming", "bushid");
    private static final NamespacedKey HARVESTABLE = new NamespacedKey("pyrofarming", "bushharvestable");
    private static final NamespacedKey OTHER_DATA = new NamespacedKey("test", "unrelated");

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void replacementCreatesCleanPaperAndCopiesOnlyFruitPresentationAndPyroMarkers() {
        ItemStack original = new ItemStack(Material.PLAYER_HEAD, 3);
        original.setData(DataComponentTypes.CUSTOM_NAME, Component.text("Pyro berry"));
        original.setData(DataComponentTypes.LORE,
                ItemLore.lore().addLine(Component.text("Fresh")).addLine(Component.text("Harvested")).build());
        original.setData(DataComponentTypes.ENCHANTMENTS, ItemEnchantments.itemEnchantments()
                .add(RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)
                        .get(NamespacedKey.minecraft("unbreaking")), 2).build());
        original.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes()
                .addModifier(Registry.ATTRIBUTE.get(NamespacedKey.minecraft("attack_damage")),
                        new AttributeModifier(new NamespacedKey("test", "harvest_bonus"), 1.0,
                                AttributeModifier.Operation.ADD_NUMBER, EquipmentSlotGroup.MAINHAND),
                        EquipmentSlotGroup.MAINHAND)
                .build());
        original.setData(DataComponentTypes.ITEM_NAME, Component.text("Do not copy this component"));
        assertTrue(original.editPersistentDataContainer(pdc -> {
            pdc.set(HARVEST_ID, PersistentDataType.STRING, "blueberry");
            pdc.set(BUSH_ID, PersistentDataType.STRING, "blueberry_bush_7");
            pdc.set(HARVESTABLE, PersistentDataType.DOUBLE, 37.25D);
            pdc.set(OTHER_DATA, PersistentDataType.STRING, "not a PyroFarming marker");
        }));
        original.setData(DataComponentTypes.CUSTOM_MODEL_DATA,
                CustomModelData.customModelData().addFloat(17).build());
        original.setData(DataComponentTypes.PROFILE,
                ResolvableProfile.resolvableProfile().uuid(
                        UUID.fromString("123e4567-e89b-12d3-a456-426614174000")).build());
        ItemStack originalBeforeTransformation = original.clone();

        ItemStack replacement = BushFruitReplacementListener.createPaper(
                original, 1201, HARVEST_ID, BUSH_ID, HARVESTABLE);

        assertNotSame(original, replacement);
        assertEquals(Material.PAPER, replacement.getType());
        assertFalse(replacement.hasData(DataComponentTypes.PROFILE));
        assertEquals(3, replacement.getAmount());
        assertEquals(Component.text("Pyro berry"), replacement.getData(DataComponentTypes.CUSTOM_NAME));
        assertEquals(original.getData(DataComponentTypes.LORE), replacement.getData(DataComponentTypes.LORE));
        assertFalse(replacement.hasData(DataComponentTypes.ENCHANTMENTS));
        assertFalse(replacement.hasData(DataComponentTypes.ATTRIBUTE_MODIFIERS));
        assertEquals(List.of(1201.0F), replacement.getData(DataComponentTypes.CUSTOM_MODEL_DATA).floats());
        assertFalse(replacement.hasData(DataComponentTypes.ITEM_NAME));
        assertEquals(Set.of(HARVEST_ID, BUSH_ID, HARVESTABLE),
                replacement.getPersistentDataContainer().getKeys());
        assertEquals("blueberry", replacement.getPersistentDataContainer()
                .get(HARVEST_ID, PersistentDataType.STRING));
        assertEquals("blueberry_bush_7", replacement.getPersistentDataContainer()
                .get(BUSH_ID, PersistentDataType.STRING));
        assertEquals(37.25D, replacement.getPersistentDataContainer()
                .get(HARVESTABLE, PersistentDataType.DOUBLE));

        assertEquals(Material.PLAYER_HEAD, original.getType());
        assertEquals(3, original.getAmount());
        assertEquals(List.of(17.0F), original.getData(DataComponentTypes.CUSTOM_MODEL_DATA).floats());
        assertTrue(original.hasData(DataComponentTypes.PROFILE));
        assertEquals(originalBeforeTransformation, original);
    }

    @Test
    void invalidModelDataLeavesTheOriginalFruitUnchanged() {
        ItemStack original = new ItemStack(Material.PLAYER_HEAD, 2);

        assertThrows(IllegalArgumentException.class,
                () -> BushFruitReplacementListener.createPaper(original, 0, HARVEST_ID, BUSH_ID, HARVESTABLE));

        assertEquals(Material.PLAYER_HEAD, original.getType());
        assertEquals(2, original.getAmount());
    }

    @Test
    void missingPyroMarkerRejectsTransformationAndPreservesOriginal() {
        ItemStack original = new ItemStack(Material.PLAYER_HEAD, 2);
        original.editPersistentDataContainer(pdc -> {
            pdc.set(HARVEST_ID, PersistentDataType.STRING, "strawberry");
            pdc.set(HARVESTABLE, PersistentDataType.DOUBLE, 100.0D);
        });
        ItemStack originalBeforeTransformation = original.clone();

        assertThrows(IllegalStateException.class, () -> BushFruitReplacementListener.createPaper(
                original, 1201, HARVEST_ID, BUSH_ID, HARVESTABLE));

        assertEquals(originalBeforeTransformation, original);
    }

    @Test
    void invalidNonFruitHeadIsRejectedAndOriginalRemainsUnchanged() {
        ItemStack original = new ItemStack(Material.PLAYER_HEAD);
        original.setData(DataComponentTypes.PROFILE,
                ResolvableProfile.resolvableProfile().uuid(
                        UUID.fromString("123e4567-e89b-12d3-a456-426614174000")).build());
        ItemStack originalBeforeTransformation = original.clone();

        assertThrows(IllegalStateException.class, () -> BushFruitReplacementListener.createPaper(
                original, 1201, HARVEST_ID, BUSH_ID, HARVESTABLE));

        assertEquals(originalBeforeTransformation, original);
    }
}