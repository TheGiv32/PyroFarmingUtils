package org.potatodesigns.pyrofarmingutils.items;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.bukkit.configuration.ConfigurationSection;
import org.potatodesigns.pyrofarmingutils.logic.WateringCanState;

public final class WateringCanConfiguration {
    private WateringCanConfiguration() {
    }

    public static List<WateringCanDefinition> load(ConfigurationSection root) {
        return load(root, ignored -> { });
    }

    public static List<WateringCanDefinition> load(ConfigurationSection root, Consumer<String> warning) {
        ConfigurationSection types = root == null ? null : root.getConfigurationSection("types");
        if (types == null || types.getKeys(false).isEmpty()) {
            throw new IllegalStateException("watering-cans.types must contain at least one watering can type.");
        }

        List<WateringCanDefinition> definitions = new ArrayList<>();
        for (String id : types.getKeys(false)) {
            ConfigurationSection can = types.getConfigurationSection(id);
            if (can == null) {
                throw new IllegalStateException("watering-cans.types." + id + " must be a configuration section.");
            }
            String itemId = optionalItemId(can, "item", "watering-cans.types." + id + ".item", warning);
            int capacity = requiredPositiveInteger(can, "water.capacity",
                    "watering-cans.types." + id + ".water.capacity");
            int perCharge = requiredPositiveInteger(can, "water.per-charge",
                    "watering-cans.types." + id + ".water.per-charge");

            Map<String, String> variants = Map.of();
            if (can.contains("visual-variants")) {
                ConfigurationSection visualSection = can.getConfigurationSection("visual-variants");
                if (visualSection == null) {
                    warning.accept("watering-cans.types." + id
                            + ".visual-variants must be a section; the valid primary ID or WATER_BUCKET will be used.");
                } else {
                    Map<String, String> configuredVariants = new HashMap<>();
                    for (String state : visualSection.getKeys(false)) {
                        if (!WateringCanState.VISUAL_STATES.contains(state)) {
                            warning.accept("Unknown watering can visual variant '" + state + "' for type '" + id
                                    + "'; it will be ignored.");
                        }
                    }
                    for (String state : WateringCanState.VISUAL_STATES) {
                        if (visualSection.contains(state)) {
                            String variantId = optionalItemId(visualSection, state,
                                    "watering-cans.types." + id + ".visual-variants." + state, warning);
                            if (variantId != null) {
                                configuredVariants.put(state, variantId);
                            }
                        }
                    }
                    variants = configuredVariants;
                }
            }

            try {
                definitions.add(new WateringCanDefinition(id, itemId, capacity, perCharge, variants));
            } catch (IllegalArgumentException exception) {
                throw new IllegalStateException("Invalid configuration for watering-cans.types." + id + ": "
                        + exception.getMessage(), exception);
            }
        }
        return List.copyOf(definitions);
    }

    private static String optionalItemId(ConfigurationSection section, String path, String fullPath,
                                         Consumer<String> warning) {
        Object value = section.get(path);
        if (!(value instanceof String text) || text.isBlank() || !text.equals(text.trim())) {
            warning.accept(fullPath + " is not configured correctly; WATER_BUCKET will be used as its appearance.");
            return null;
        }
        if (!WateringCanDefinition.isValidItemId(text)) {
            warning.accept(fullPath + " ('" + text + "') is not a valid ItemsAdder ID; the valid primary ID or WATER_BUCKET will be used.");
            return null;
        }
        return text;
    }

    private static int requiredPositiveInteger(ConfigurationSection section, String path, String fullPath) {
        Object value = section.get(path);
        if (!(value instanceof Number number)) {
            throw new IllegalStateException(fullPath + " must be a positive integer.");
        }
        double numericValue = number.doubleValue();
        if (!Double.isFinite(numericValue) || numericValue != Math.rint(numericValue)
                || numericValue <= 0 || numericValue > Integer.MAX_VALUE) {
            throw new IllegalStateException(fullPath + " must be a positive integer.");
        }
        return (int) numericValue;
    }
}