package org.potatodesigns.pyrofarmingutils.items;

import org.bukkit.Material;

public enum SkillMenuIconState {
    COAL(Material.COAL, "coal"),
    COAL_BLOCK(Material.COAL_BLOCK, "coal-block"),
    REDSTONE_BLOCK(Material.REDSTONE_BLOCK, "redstone-block"),
    EMERALD_BLOCK(Material.EMERALD_BLOCK, "emerald-block"),
    EMERALD(Material.EMERALD, "emerald");

    private final Material originalMaterial;
    private final String configKey;

    SkillMenuIconState(Material originalMaterial, String configKey) {
        this.originalMaterial = originalMaterial;
        this.configKey = configKey;
    }

    public Material originalMaterial() {
        return originalMaterial;
    }

    public String configKey() {
        return configKey;
    }

    public static SkillMenuIconState fromMaterial(Material material) {
        for (SkillMenuIconState state : values()) {
            if (state.originalMaterial == material) {
                return state;
            }
        }
        return null;
    }

    public static SkillMenuIconState fromConfigKey(String key) {
        for (SkillMenuIconState state : values()) {
            if (state.configKey.equalsIgnoreCase(key)) {
                return state;
            }
        }
        return null;
    }
}