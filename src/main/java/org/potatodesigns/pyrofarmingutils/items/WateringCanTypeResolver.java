package org.potatodesigns.pyrofarmingutils.items;

import java.util.Locale;
import java.util.Map;
import java.util.Set;

final class WateringCanTypeResolver {
    private WateringCanTypeResolver() {
    }

    static String resolvePdcTypeId(String storedTypeId, Integer storedCharges, Set<String> knownTypeIds) {
        if (storedTypeId == null || storedCharges == null || !knownTypeIds.contains(storedTypeId)) {
            return null;
        }
        return storedTypeId;
    }

    static void registerItemsAdderId(String itemId, String typeId, Map<String, String> uniqueItemTypes,
                                     Set<String> ambiguousItemIds) {
        String normalized = itemId.toLowerCase(Locale.ROOT);
        if (ambiguousItemIds.contains(normalized)) {
            return;
        }
        String previousType = uniqueItemTypes.putIfAbsent(normalized, typeId);
        if (previousType != null && !previousType.equals(typeId)) {
            uniqueItemTypes.remove(normalized);
            ambiguousItemIds.add(normalized);
        }
    }

    static String resolveItemsAdderTypeId(String itemId, Map<String, String> uniqueItemTypes) {
        return itemId == null ? null : uniqueItemTypes.get(itemId.toLowerCase(Locale.ROOT));
    }
}