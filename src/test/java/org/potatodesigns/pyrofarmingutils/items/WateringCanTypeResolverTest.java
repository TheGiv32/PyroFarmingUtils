package org.potatodesigns.pyrofarmingutils.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WateringCanTypeResolverTest {
    @Test
    void vanillaAppearanceRequiresBothValidPdcIdentityAndCharges() {
        Set<String> types = Set.of("basic", "deluxe");
        assertEquals("basic", WateringCanTypeResolver.resolvePdcTypeId("basic", 2, types));
        assertNull(WateringCanTypeResolver.resolvePdcTypeId(null, 2, types));
        assertNull(WateringCanTypeResolver.resolvePdcTypeId("basic", null, types));
        assertNull(WateringCanTypeResolver.resolvePdcTypeId("unknown", 2, types));
    }

    @Test
    void sharedVisualIdsAreNotResolvedToAnArbitraryType() {
        Map<String, String> uniqueItemTypes = new HashMap<>();
        Set<String> ambiguousItemIds = new HashSet<>();

        WateringCanTypeResolver.registerItemsAdderId("potatodesigns:shared", "basic",
                uniqueItemTypes, ambiguousItemIds);
        WateringCanTypeResolver.registerItemsAdderId("potatodesigns:shared", "deluxe",
                uniqueItemTypes, ambiguousItemIds);
        WateringCanTypeResolver.registerItemsAdderId("potatodesigns:shared", "third",
                uniqueItemTypes, ambiguousItemIds);
        WateringCanTypeResolver.registerItemsAdderId("potatodesigns:unique", "basic",
                uniqueItemTypes, ambiguousItemIds);

        assertNull(WateringCanTypeResolver.resolveItemsAdderTypeId("potatodesigns:shared", uniqueItemTypes));
        assertEquals("basic", WateringCanTypeResolver.resolveItemsAdderTypeId("potatodesigns:unique", uniqueItemTypes));
        assertTrue(ambiguousItemIds.contains("potatodesigns:shared"));
    }
}