package org.potatodesigns.pyrofarmingutils.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.List;
import java.util.Map;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;
import org.potatodesigns.pyrofarmingutils.logic.WateringCanState;

class ItemsAdderWateringCansSharedIdTest {
    private ItemsAdderWateringCans wateringCans;

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
        JavaPlugin plugin = MockBukkit.createMockPlugin();
        WateringCanDefinition smallDefinition = new WateringCanDefinition("small", "potatodesigns:shared",
                2, 100, Map.of(
                        "empty", "potatodesigns:shared",
                        "partial", "potatodesigns:shared",
                        "full", "potatodesigns:shared"));
        WateringCanDefinition largeDefinition = new WateringCanDefinition("large", "potatodesigns:shared",
                5, 250, Map.of(
                        "empty", "potatodesigns:shared",
                        "partial", "potatodesigns:shared",
                        "full", "potatodesigns:shared"));
        wateringCans = ItemsAdderWateringCans.load(plugin, List.of(smallDefinition, largeDefinition), ignored -> { });
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void sharedAppearanceKeepsPdcTypeCapacityDoseAndChargeStatesIndependent() {
        ItemStack smallEmpty = wateringCans.create("small", 0);
        ItemStack smallPartial = wateringCans.find(smallEmpty).withCharges(1);
        ItemStack smallFull = wateringCans.find(smallPartial).withCharges(2);
        ItemStack largePartial = wateringCans.create("large", 2);

        ItemsAdderWateringCan smallType = wateringCans.find(smallFull);
        ItemsAdderWateringCan largeType = wateringCans.find(largePartial);

        assertSame(wateringCans.find(smallEmpty), smallType);
        assertEquals(2, smallType.getCapacity());
        assertEquals(100, smallType.getWaterPerCharge());
        assertEquals(1, smallType.getCharges(smallPartial));
        assertEquals("partial", WateringCanState.visualVariantForCharges(
                smallType.getCharges(smallPartial), smallType.getCapacity()));
        assertEquals(2, smallType.getCharges(smallFull));
        assertEquals("full", WateringCanState.visualVariantForCharges(
                smallType.getCharges(smallFull), smallType.getCapacity()));
        assertSame(wateringCans.find(largePartial), largeType);
        assertEquals(5, largeType.getCapacity());
        assertEquals(250, largeType.getWaterPerCharge());
        assertEquals(2, largeType.getCharges(largePartial));
        assertEquals("partial", WateringCanState.visualVariantForCharges(
                largeType.getCharges(largePartial), largeType.getCapacity()));
        assertEquals(Material.WATER_BUCKET, smallFull.getType());
        assertEquals(Material.WATER_BUCKET, largePartial.getType());
    }

}