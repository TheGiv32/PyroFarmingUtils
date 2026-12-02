package org.potatodesigns.pyrofarmingutils.items;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.configuration.ConfigurationSection;

public record BushFruitReplacementConfiguration(boolean enabled, Map<String, Integer> customModelData) {
    public BushFruitReplacementConfiguration {
        customModelData = customModelData == null ? Map.of() : Map.copyOf(customModelData);
    }

    public static BushFruitReplacementConfiguration load(ConfigurationSection section) {
        if (section == null) {
            return new BushFruitReplacementConfiguration(false, Map.of());
        }

        boolean enabled = false;
        if (section.contains("enabled")) {
            Object value = section.get("enabled");
            if (!(value instanceof Boolean configuredEnabled)) {
                throw new IllegalStateException("fruit-replacement.enabled must be true or false.");
            }
            enabled = configuredEnabled;
        }

        Map<String, Integer> customModelData = new HashMap<>();
        if (section.contains("custom-model-data")) {
            ConfigurationSection models = section.getConfigurationSection("custom-model-data");
            if (models == null) {
                throw new IllegalStateException("fruit-replacement.custom-model-data must be a section.");
            }
            for (String harvestId : models.getKeys(false)) {
                if (harvestId.isBlank() || !harvestId.equals(harvestId.trim())) {
                    throw new IllegalStateException("Harvest IDs in fruit-replacement.custom-model-data must be non-empty and have no surrounding whitespace.");
                }
                customModelData.put(harvestId, requiredPositiveInteger(models.get(harvestId), harvestId));
            }
        }
        return new BushFruitReplacementConfiguration(enabled, customModelData);
    }

    public Integer modelDataFor(String harvestId) {
        return customModelData.get(harvestId);
    }

    private static int requiredPositiveInteger(Object value, String harvestId) {
        if (!(value instanceof Number number)) {
            throw new IllegalStateException("fruit-replacement.custom-model-data." + harvestId
                    + " must be a positive integer.");
        }
        double numericValue = number.doubleValue();
        if (!Double.isFinite(numericValue) || numericValue != Math.rint(numericValue)
                || numericValue <= 0 || numericValue > Integer.MAX_VALUE) {
            throw new IllegalStateException("fruit-replacement.custom-model-data." + harvestId
                    + " must be a positive integer.");
        }
        return (int) numericValue;
    }
}