package org.potatodesigns.pyrofarmingutils.configuration;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class ModuleConfigurationValidatorTest {
    @Test
    void defaultModuleResourcesPassTheirIndependentValidators() {
        assertTrue(ModuleConfigurationValidator.wateringCans(load("/modules/watering-cans.yml")).isEmpty());
        assertTrue(ModuleConfigurationValidator.bushReplacements(load("/modules/bush-replacements.yml")).isEmpty());
        assertTrue(ModuleConfigurationValidator.menuIcons(load("/modules/menu-icons.yml")).isEmpty());
    }

    @Test
    void reportsMultipleWateringCanProblemsWithExactPaths() {
        YamlConfiguration yaml = yaml("""
                watering-cans:
                  types:
                    basic:
                      item: malformed-id
                      water:
                        capacity: 0
                        per-charge: invalid
                """);

        List<String> problems = ModuleConfigurationValidator.wateringCans(yaml);

        assertTrue(problems.stream().anyMatch(value -> value.contains("watering-cans.types.basic.item")));
        assertTrue(problems.stream().anyMatch(value -> value.contains("watering-cans.types.basic.water.capacity")));
        assertTrue(problems.stream().anyMatch(value -> value.contains("watering-cans.types.basic.water.per-charge")));
    }

    @Test
    void acceptsDuplicateWateringCanIdsButStillRejectsMalformedIds() {
        YamlConfiguration duplicates = yaml("""
                watering-cans:
                  types:
                    first:
                      item: "potatodesigns:shared"
                      water:
                        capacity: 2
                        per-charge: 100
                      visual-variants:
                        empty: "potatodesigns:shared"
                        partial: "potatodesigns:shared"
                        full: "potatodesigns:shared"
                    second:
                      item: "potatodesigns:shared"
                      water:
                        capacity: 4
                        per-charge: 250
                """);
        YamlConfiguration malformed = yaml("""
                watering-cans:
                  types:
                    first:
                      item: invalid-id
                      water:
                        capacity: 2
                        per-charge: 100
                """);

        assertTrue(ModuleConfigurationValidator.wateringCans(duplicates).isEmpty());
        assertTrue(ModuleConfigurationValidator.wateringCans(malformed).stream()
                .anyMatch(value -> value.contains("watering-cans.types.first.item")));
    }

    @Test
    void reportsInvalidMenuMaterialsModelsAndItemsAdderIdsTogether() {
        YamlConfiguration yaml = yaml("""
                menu-icons:
                  farm-skills-main:
                    enabled: true
                    coal:
                      material: NOT_A_MATERIAL
                      custom-model-data: -1
                    emerald:
                      itemsadder: invalid
                  codex-plants:
                    enabled: false
                    plant-level-restriction: {}
                """);

        List<String> problems = ModuleConfigurationValidator.menuIcons(yaml);

        assertTrue(problems.stream().anyMatch(value -> value.contains("menu-icons.farm-skills-main.coal.material")));
        assertTrue(problems.stream().anyMatch(value -> value.contains("menu-icons.farm-skills-main.coal.custom-model-data")));
        assertTrue(problems.stream().anyMatch(value -> value.contains("menu-icons.farm-skills-main.emerald.itemsadder")));
    }

    private static YamlConfiguration load(String resource) {
        try (InputStreamReader reader = new InputStreamReader(
                ModuleConfigurationValidatorTest.class.getResourceAsStream(resource), StandardCharsets.UTF_8)) {
            return YamlConfiguration.loadConfiguration(reader);
        } catch (Exception exception) {
            throw new IllegalStateException("Could not load module test resource " + resource + ".", exception);
        }
    }

    private static YamlConfiguration yaml(String contents) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(contents);
        } catch (org.bukkit.configuration.InvalidConfigurationException exception) {
            throw new IllegalArgumentException(exception);
        }
        return yaml;
    }
}