package org.potatodesigns.pyrofarmingutils.items;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BiPredicate;
import java.util.function.Consumer;
import java.util.function.Function;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

public final class MenuIconService {
    private static final NamespacedKey PLANT_ID_KEY = new NamespacedKey("pyrofarming", "plantid");
    private final Map<SkillMenuIconState, ItemStack> skillTemplates;
    private final ItemStack plantLevelRestrictionTemplate;
    private final BiPredicate<Player, ItemStack> plantLevelRestrictionDetector;

    private MenuIconService(Map<SkillMenuIconState, ItemStack> skillTemplates,
                            ItemStack plantLevelRestrictionTemplate,
                            BiPredicate<Player, ItemStack> plantLevelRestrictionDetector) {
        this.skillTemplates = Map.copyOf(skillTemplates);
        this.plantLevelRestrictionTemplate = plantLevelRestrictionTemplate == null
                ? null : plantLevelRestrictionTemplate.clone();
        this.plantLevelRestrictionDetector = plantLevelRestrictionDetector;
    }

    public static MenuIconService load(MenuIconConfiguration configuration, Consumer<String> warning,
                                       Function<String, ItemStack> itemsAdderResolver) {
        return load(configuration, warning, itemsAdderResolver, null);
    }

    public static MenuIconService load(MenuIconConfiguration configuration, Consumer<String> warning,
                                       Function<String, ItemStack> itemsAdderResolver,
                                       BiPredicate<Player, ItemStack> plantLevelRestrictionDetector) {
        Map<SkillMenuIconState, ItemStack> skillTemplates = new EnumMap<>(SkillMenuIconState.class);
        if (configuration.enabled()) {
            for (Map.Entry<SkillMenuIconState, MenuIconConfiguration.IconDefinition> entry
                    : configuration.icons().entrySet()) {
                ItemStack template = resolveTemplate(entry.getValue(),
                        "menu-icons.farm-skills-main." + entry.getKey().configKey(),
                        warning, itemsAdderResolver);
                if (template != null) {
                    skillTemplates.put(entry.getKey(), template);
                }
            }
        }

        ItemStack plantRestrictionTemplate = null;
        MenuIconConfiguration.IconDefinition plantRestriction = configuration.plantLevelRestriction();
        if (configuration.codexPlantsEnabled() && plantRestriction != null) {
            plantRestrictionTemplate = resolveTemplate(plantRestriction,
                    "menu-icons.codex-plants.plant-level-restriction", warning, itemsAdderResolver);
            if (plantRestrictionTemplate != null && plantLevelRestrictionDetector == null) {
                warning.accept("The PyroFarming plant-level adapter is unavailable; Codex BARRIER icons will remain unchanged.");
            }
        }
        return new MenuIconService(skillTemplates, plantRestrictionTemplate, plantLevelRestrictionDetector);
    }

    public boolean replace(ItemStack original) {
        if (original == null) {
            return false;
        }
        SkillMenuIconState state = SkillMenuIconState.fromMaterial(original.getType());
        ItemStack template = state == null ? null : skillTemplates.get(state);
        if (template == null) {
            return false;
        }

        applyTemplate(original, template);
        return true;
    }

    public boolean replacePlantLevelRestriction(Player player, ItemStack original) {
        if (player == null || original == null || plantLevelRestrictionTemplate == null
                || plantLevelRestrictionDetector == null || !plantLevelRestrictionDetector.test(player, original)) {
            return false;
        }
        applyTemplate(original, plantLevelRestrictionTemplate);
        return true;
    }

    public boolean hasSkillIcons() {
        return !skillTemplates.isEmpty();
    }

    public boolean hasPlantLevelRestrictionIcon() {
        return plantLevelRestrictionTemplate != null && plantLevelRestrictionDetector != null;
    }

    public boolean hasPotentialCodexPlant(ItemStack item) {
        return hasPlantLevelRestrictionIcon() && item != null && item.hasItemMeta()
                && item.getItemMeta().getPersistentDataContainer().has(PLANT_ID_KEY, PersistentDataType.STRING);
    }

    private static void applyTemplate(ItemStack original, ItemStack template) {
        original.setType(template.getType());
        ItemMeta targetMeta = original.getItemMeta();
        ItemMeta templateMeta = template.getItemMeta();
        if (templateMeta != null && templateMeta.hasCustomModelData()) {
            targetMeta.setCustomModelData(templateMeta.getCustomModelData());
        }
        if (templateMeta != null && templateMeta.getItemModel() != null) {
            targetMeta.setItemModel(templateMeta.getItemModel());
        }
        if (templateMeta != null) {
            templateMeta.getPersistentDataContainer().copyTo(targetMeta.getPersistentDataContainer(), false);
        }
        original.setItemMeta(targetMeta);
    }

    private static ItemStack resolveTemplate(MenuIconConfiguration.IconDefinition definition, String path,
                                             Consumer<String> warning,
                                             Function<String, ItemStack> itemsAdderResolver) {
        ItemStack template;
        if (definition.itemsAdderId() != null) {
            try {
                template = itemsAdderResolver.apply(definition.itemsAdderId());
            } catch (RuntimeException | LinkageError exception) {
                warning.accept("Could not load ItemsAdder icon '" + definition.itemsAdderId()
                        + "' for " + path + "; the original icon will be kept. " + errorDescription(exception));
                return null;
            }
            if (template == null || template.getType().isAir()) {
                warning.accept("ItemsAdder icon '" + definition.itemsAdderId()
                        + "' for " + path + " does not exist or is unavailable; the original icon will be kept.");
                return null;
            }
        } else {
            template = new ItemStack(definition.material());
            if (definition.customModelData() != null) {
                ItemMeta meta = template.getItemMeta();
                meta.setCustomModelData(definition.customModelData());
                template.setItemMeta(meta);
            }
        }
        return template.clone();
    }

    private static String errorDescription(Throwable exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}