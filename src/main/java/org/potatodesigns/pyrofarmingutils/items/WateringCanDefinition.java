package org.potatodesigns.pyrofarmingutils.items;

import java.util.LinkedHashMap;
import java.util.Map;
import org.potatodesigns.pyrofarmingutils.logic.WateringCanState;

public record WateringCanDefinition(String id, String itemId, int capacity, int waterPerCharge,
                                    Map<String, String> visualVariants) {
    public WateringCanDefinition {
        if (id == null || !id.matches("[a-z0-9][a-z0-9._-]*")) {
            throw new IllegalArgumentException("The internal ID must use lowercase letters, numbers, dots, hyphens, or underscores.");
        }
        if (!isValidItemId(itemId)) {
            itemId = null;
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("water.capacity must be a positive integer for " + id + ".");
        }
        if (waterPerCharge <= 0) {
            throw new IllegalArgumentException("water.per-charge must be a positive integer for " + id + ".");
        }

        Map<String, String> usableVariants = new LinkedHashMap<>();
        if (visualVariants != null) {
            for (Map.Entry<String, String> variant : visualVariants.entrySet()) {
                if (!WateringCanState.VISUAL_STATES.contains(variant.getKey())
                        || !isValidItemId(variant.getValue())) {
                    continue;
                }
                usableVariants.put(variant.getKey(), variant.getValue());
            }
        }
        visualVariants = Map.copyOf(usableVariants);
    }

    public String visualId(String state) {
        return visualVariants.getOrDefault(state, itemId);
    }

    public static boolean isValidItemId(String itemId) {
        return itemId != null && itemId.matches("[a-z0-9._-]+:[a-z0-9/._-]+");
    }
}