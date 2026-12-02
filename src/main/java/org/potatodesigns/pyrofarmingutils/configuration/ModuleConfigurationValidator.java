package org.potatodesigns.pyrofarmingutils.configuration;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.potatodesigns.pyrofarmingutils.items.SkillMenuIconState;
import org.potatodesigns.pyrofarmingutils.items.WateringCanDefinition;

public final class ModuleConfigurationValidator {
    private ModuleConfigurationValidator() {
    }

    public static List<String> wateringCans(ConfigurationSection file) {
        List<String> errors = new ArrayList<>();
        ConfigurationSection root = requiredSection(file, "watering-cans", "modules/watering-cans.yml",
                "watering-cans", errors);
        ConfigurationSection types = requiredSection(root, "types", "modules/watering-cans.yml",
                "watering-cans.types", errors);
        if (types == null) {
            return List.copyOf(errors);
        }
        if (types.getKeys(false).isEmpty()) {
            errors.add("modules/watering-cans.yml: watering-cans.types must contain at least one type.");
        }
        for (String id : types.getKeys(false)) {
            String path = "watering-cans.types." + id;
            ConfigurationSection can = requiredSection(types, id, "modules/watering-cans.yml", path, errors);
            if (can == null) {
                continue;
            }
            if (id.isBlank() || !id.matches("[a-z0-9][a-z0-9._-]*")) {
                errors.add("modules/watering-cans.yml: " + path + " must use a lowercase configuration ID.");
            }
            validateOptionalItemId(can, "item", path + ".item", "modules/watering-cans.yml", errors);
            ConfigurationSection water = requiredSection(can, "water", "modules/watering-cans.yml",
                    path + ".water", errors);
            if (water != null) {
                validatePositiveInteger(water.get("capacity"), path + ".water.capacity",
                        "modules/watering-cans.yml", errors);
                validatePositiveInteger(water.get("per-charge"), path + ".water.per-charge",
                        "modules/watering-cans.yml", errors);
            }
            if (can.contains("visual-variants")) {
                ConfigurationSection variants = can.getConfigurationSection("visual-variants");
                if (variants == null) {
                    errors.add("modules/watering-cans.yml: " + path + ".visual-variants must be a section.");
                } else {
                    for (String state : variants.getKeys(false)) {
                        if (!Set.of("empty", "partial", "full").contains(state)) {
                            errors.add("modules/watering-cans.yml: " + path + ".visual-variants." + state
                                    + " is not a supported visual state.");
                            continue;
                        }
                        validateOptionalItemId(variants, state, path + ".visual-variants." + state,
                                "modules/watering-cans.yml", errors);
                    }
                }
            }
        }
        return List.copyOf(errors);
    }

    public static List<String> bushReplacements(ConfigurationSection file) {
        List<String> errors = new ArrayList<>();
        ConfigurationSection replacement = requiredSection(file, "fruit-replacement", "modules/bush-replacements.yml",
                "fruit-replacement", errors);
        if (replacement == null) {
            return List.copyOf(errors);
        }
        validateBoolean(replacement, "enabled", "fruit-replacement.enabled", "modules/bush-replacements.yml", errors);
        if (replacement.contains("custom-model-data")) {
            ConfigurationSection modelData = replacement.getConfigurationSection("custom-model-data");
            if (modelData == null) {
                errors.add("modules/bush-replacements.yml: fruit-replacement.custom-model-data must be a section.");
            } else {
                for (String harvestId : modelData.getKeys(false)) {
                    if (harvestId.isBlank() || !harvestId.equals(harvestId.trim())) {
                        errors.add("modules/bush-replacements.yml: fruit-replacement.custom-model-data." + harvestId
                                + " must be a non-empty ID without surrounding whitespace.");
                    }
                    validatePositiveInteger(modelData.get(harvestId),
                            "fruit-replacement.custom-model-data." + harvestId,
                            "modules/bush-replacements.yml", errors);
                }
            }
        }
        return List.copyOf(errors);
    }

    public static List<String> menuIcons(ConfigurationSection file) {
        List<String> errors = new ArrayList<>();
        ConfigurationSection root = requiredSection(file, "menu-icons", "modules/menu-icons.yml", "menu-icons", errors);
        if (root == null) {
            return List.copyOf(errors);
        }
        ConfigurationSection skills = requiredSection(root, "farm-skills-main", "modules/menu-icons.yml",
                "menu-icons.farm-skills-main", errors);
        ConfigurationSection codex = requiredSection(root, "codex-plants", "modules/menu-icons.yml",
                "menu-icons.codex-plants", errors);
        if (skills != null) {
            validateBoolean(skills, "enabled", "menu-icons.farm-skills-main.enabled", "modules/menu-icons.yml", errors);
            for (String key : skills.getKeys(false)) {
                if (key.equals("enabled")) {
                    continue;
                }
                if (SkillMenuIconState.fromConfigKey(key) == null) {
                    errors.add("modules/menu-icons.yml: menu-icons.farm-skills-main." + key
                            + " is not a supported icon state.");
                    continue;
                }
                validateIcon(skills, key, "menu-icons.farm-skills-main." + key, errors);
            }
        }
        if (codex != null) {
            validateBoolean(codex, "enabled", "menu-icons.codex-plants.enabled", "modules/menu-icons.yml", errors);
            for (String key : codex.getKeys(false)) {
                if (key.equals("enabled")) {
                    continue;
                }
                if (!key.equals("plant-level-restriction")) {
                    errors.add("modules/menu-icons.yml: menu-icons.codex-plants." + key
                            + " is not a supported icon state.");
                    continue;
                }
                validateIcon(codex, key, "menu-icons.codex-plants." + key, errors);
            }
        }
        return List.copyOf(errors);
    }

    private static void validateIcon(ConfigurationSection parent, String key, String path, List<String> errors) {
        ConfigurationSection icon = parent.getConfigurationSection(key);
        if (icon == null) {
            errors.add("modules/menu-icons.yml: " + path + " must be a section.");
            return;
        }
        if (icon.contains("enabled") && !(icon.get("enabled") instanceof Boolean)) {
            errors.add("modules/menu-icons.yml: " + path + ".enabled must be true or false.");
        }
        if (Boolean.FALSE.equals(icon.get("enabled"))) {
            return;
        }
        Object itemsAdder = icon.get("itemsadder");
        Object materialValue = icon.get("material");
        boolean hasItemsAdder = itemsAdder != null && !itemsAdder.toString().isBlank();
        boolean hasMaterial = materialValue != null && !materialValue.toString().isBlank();
        if (!hasItemsAdder && !hasMaterial && !Boolean.TRUE.equals(icon.get("enabled"))) {
            return;
        }
        if (hasItemsAdder == hasMaterial) {
            errors.add("modules/menu-icons.yml: " + path + " must specify exactly one of itemsadder or material.");
            return;
        }
        if (hasItemsAdder && (!(itemsAdder instanceof String id) || !WateringCanDefinition.isValidItemId(id))) {
            errors.add("modules/menu-icons.yml: " + path + ".itemsadder must be a valid namespace:id.");
        }
        if (hasMaterial) {
            if (!(materialValue instanceof String name)) {
                errors.add("modules/menu-icons.yml: " + path + ".material must be a Bukkit material name.");
            } else {
                Material material = Material.matchMaterial(name);
                if (material == null || !material.isItem() || material.isAir()) {
                    errors.add("modules/menu-icons.yml: " + path + ".material is not a valid item material.");
                }
            }
        }
        if (icon.contains("custom-model-data")) {
            validateNonNegativeInteger(icon.get("custom-model-data"), path + ".custom-model-data", errors);
        }
        if (hasItemsAdder && icon.contains("custom-model-data")) {
            errors.add("modules/menu-icons.yml: " + path
                    + " cannot combine itemsadder with custom-model-data.");
        }
    }

    private static void validateOptionalItemId(ConfigurationSection section, String key, String path,
                                               String file, List<String> errors) {
        if (!section.contains(key)) {
            return;
        }
        Object value = section.get(key);
        if (!(value instanceof String id) || id.isBlank() || !WateringCanDefinition.isValidItemId(id)) {
            errors.add(file + ": " + path + " must be a valid ItemsAdder namespace:id.");
            return;
        }
    }

    private static void validatePositiveInteger(Object value, String path, String file, List<String> errors) {
        if (!(value instanceof Number number)) {
            errors.add(file + ": " + path + " must be a positive integer.");
            return;
        }
        double numericValue = number.doubleValue();
        if (!Double.isFinite(numericValue) || numericValue != Math.rint(numericValue)
                || numericValue <= 0 || numericValue > Integer.MAX_VALUE) {
            errors.add(file + ": " + path + " must be a positive integer.");
        }
    }

    private static void validateNonNegativeInteger(Object value, String path, List<String> errors) {
        if (!(value instanceof Number number)) {
            errors.add("modules/menu-icons.yml: " + path + " must be a non-negative integer.");
            return;
        }
        double numericValue = number.doubleValue();
        if (!Double.isFinite(numericValue) || numericValue != Math.rint(numericValue)
                || numericValue < 0 || numericValue > Integer.MAX_VALUE) {
            errors.add("modules/menu-icons.yml: " + path + " must be a non-negative integer.");
        }
    }

    private static void validateBoolean(ConfigurationSection section, String key, String path, String file,
                                         List<String> errors) {
        if (!(section.get(key) instanceof Boolean)) {
            errors.add(file + ": " + path + " must be true or false.");
        }
    }

    private static ConfigurationSection requiredSection(ConfigurationSection parent, String key, String file,
                                                         String path, List<String> errors) {
        ConfigurationSection section = parent == null ? null : parent.getConfigurationSection(key);
        if (section == null) {
            errors.add(file + ": " + path + " must be a section.");
        }
        return section;
    }
}