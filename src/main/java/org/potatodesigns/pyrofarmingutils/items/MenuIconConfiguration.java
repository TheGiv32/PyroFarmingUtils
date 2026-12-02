package org.potatodesigns.pyrofarmingutils.items;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;

public record MenuIconConfiguration(boolean enabled, Map<SkillMenuIconState, IconDefinition> icons,
                                    boolean codexPlantsEnabled, IconDefinition plantLevelRestriction) {
    public MenuIconConfiguration {
        icons = icons == null ? Map.of() : Map.copyOf(icons);
    }

    public MenuIconConfiguration(boolean enabled, Map<SkillMenuIconState, IconDefinition> icons) {
        this(enabled, icons, false, null);
    }

    public boolean hasCustomizations() {
        return enabled && !icons.isEmpty() || codexPlantsEnabled && plantLevelRestriction != null;
    }

    public boolean requiresItemsAdder() {
        if (enabled && icons.values().stream().anyMatch(IconDefinition::usesItemsAdder)) {
            return true;
        }
        return codexPlantsEnabled && plantLevelRestriction != null && plantLevelRestriction.usesItemsAdder();
    }

    public static MenuIconConfiguration load(ConfigurationSection section, Consumer<String> warning) {
        if (section == null) {
            return new MenuIconConfiguration(false, Map.of(), false, null);
        }

        ConfigurationSection skillsMenu = section.getConfigurationSection("farm-skills-main");
        if (skillsMenu == null) {
            if (section.contains("farm-skills-main")) {
                warning.accept("menu-icons.farm-skills-main must be a section.");
            }
        }

        boolean enabled = readEnabled(skillsMenu, "menu-icons.farm-skills-main", warning);
        Map<SkillMenuIconState, IconDefinition> icons = new EnumMap<>(SkillMenuIconState.class);
        if (skillsMenu != null) {
            for (String configuredState : skillsMenu.getKeys(false)) {
                SkillMenuIconState state = SkillMenuIconState.fromConfigKey(configuredState);
                if (state == null) {
                    if (!configuredState.equalsIgnoreCase("enabled")) {
                        warning.accept("Unknown menu icon state: menu-icons.farm-skills-main."
                                + configuredState + ".");
                    }
                    continue;
                }
                ConfigurationSection icon = skillsMenu.getConfigurationSection(configuredState);
                if (icon == null) {
                    if (skillsMenu.get(configuredState) != null) {
                        warning.accept("menu-icons.farm-skills-main." + configuredState + " must be a section.");
                    }
                    continue;
                }
                IconDefinition definition = parseConfiguredIcon(
                        icon, "menu-icons.farm-skills-main." + configuredState, warning);
                if (definition != null) {
                    icons.put(state, definition);
                }
            }
        }

        ConfigurationSection codexMenu = section.getConfigurationSection("codex-plants");
        if (codexMenu == null && section.contains("codex-plants")) {
            warning.accept("menu-icons.codex-plants must be a section.");
        }
        boolean codexEnabled = readEnabled(codexMenu, "menu-icons.codex-plants", warning);
        IconDefinition restriction = null;
        if (codexMenu != null) {
            ConfigurationSection icon = codexMenu.getConfigurationSection("plant-level-restriction");
            if (icon == null) {
                if (codexMenu.get("plant-level-restriction") != null) {
                    warning.accept("menu-icons.codex-plants.plant-level-restriction must be a section.");
                }
            } else {
                restriction = parseConfiguredIcon(icon,
                        "menu-icons.codex-plants.plant-level-restriction", warning);
            }
            for (String key : codexMenu.getKeys(false)) {
                if (!key.equalsIgnoreCase("enabled") && !key.equalsIgnoreCase("plant-level-restriction")) {
                    warning.accept("Unknown Codex menu option: menu-icons.codex-plants." + key + ".");
                }
            }
        }
        return new MenuIconConfiguration(enabled, icons, codexEnabled, restriction);
    }

    private static boolean readEnabled(ConfigurationSection section, String path, Consumer<String> warning) {
        if (section == null) {
            return false;
        }
        Object enabledValue = section.get("enabled");
        if (enabledValue != null && !(enabledValue instanceof Boolean)) {
            warning.accept(path + ".enabled must be true or false; customization will be disabled.");
            return false;
        }
        return Boolean.TRUE.equals(enabledValue);
    }

    private static IconDefinition parseConfiguredIcon(ConfigurationSection icon, String path,
                                                       Consumer<String> warning) {
        Object enabledValue = icon.get("enabled");
        if (enabledValue != null && !(enabledValue instanceof Boolean)) {
            warning.accept(path + ".enabled must be true or false.");
            return null;
        }
        if (Boolean.FALSE.equals(enabledValue)) {
            return null;
        }
        if (!icon.contains("itemsadder") && !icon.contains("material")
                && !icon.contains("custom-model-data") && !Boolean.TRUE.equals(enabledValue)) {
            return null;
        }
        return parseDefinition(path, icon, warning);
    }

    private static IconDefinition parseDefinition(String path, ConfigurationSection section,
                                                  Consumer<String> warning) {
        Object itemsAdderValue = section.get("itemsadder");
        Object materialValue = section.get("material");
        boolean hasItemsAdderId = itemsAdderValue != null && !itemsAdderValue.toString().isBlank();
        boolean hasMaterial = materialValue != null && !materialValue.toString().isBlank();
        if (hasItemsAdderId == hasMaterial) {
            warning.accept(path + " must specify exactly one of 'itemsadder' or 'material'.");
            return null;
        }

        if (hasItemsAdderId) {
            if (!(itemsAdderValue instanceof String itemsAdderId) || !isValidItemsAdderId(itemsAdderId)) {
                warning.accept(path + ".itemsadder must be a valid ItemsAdder namespace:id.");
                return null;
            }
            if (section.contains("custom-model-data")) {
                warning.accept(path + " cannot combine 'itemsadder' with 'custom-model-data'.");
                return null;
            }
            return new IconDefinition(itemsAdderId, null, null);
        }

        if (!(materialValue instanceof String materialName)) {
            warning.accept(path + ".material must be a Bukkit material.");
            return null;
        }
        Material material = Material.matchMaterial(materialName);
        if (material == null || !material.isItem() || material.isAir()) {
            warning.accept(path + ".material is not a valid item material: " + materialName + ".");
            return null;
        }
        Integer customModelData = null;
        if (section.contains("custom-model-data")) {
            Object value = section.get("custom-model-data");
            if (!(value instanceof Number number) || !isNonNegativeInteger(number)) {
                warning.accept(path + ".custom-model-data must be a non-negative integer.");
                return null;
            }
            customModelData = number.intValue();
        }
        return new IconDefinition(null, material, customModelData);
    }

    private static boolean isValidItemsAdderId(String id) {
        return id.equals(id.trim()) && id.matches("[a-z0-9._-]+:[a-z0-9/._-]+");
    }

    private static boolean isNonNegativeInteger(Number number) {
        double value = number.doubleValue();
        return Double.isFinite(value) && value == Math.rint(value) && value >= 0 && value <= Integer.MAX_VALUE;
    }

    public record IconDefinition(String itemsAdderId, Material material, Integer customModelData) {
        public IconDefinition {
            if ((itemsAdderId == null) == (material == null)) {
                throw new IllegalArgumentException("Exactly one icon source must be configured.");
            }
        }

        public boolean usesItemsAdder() {
            return itemsAdderId != null;
        }
    }
}