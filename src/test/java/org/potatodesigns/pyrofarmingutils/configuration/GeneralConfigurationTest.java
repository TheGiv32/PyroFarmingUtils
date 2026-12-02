package org.potatodesigns.pyrofarmingutils.configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class GeneralConfigurationTest {
    @Test
    void loadsIndependentModuleSwitchesAndEnglishLanguage() {
        YamlConfiguration yaml = yaml("""
                lang: en
                modules:
                  watering-cans: true
                  bush-replacements: false
                  menu-icons: true
                """);

        GeneralConfiguration.LoadResult result = GeneralConfiguration.load(yaml);

        assertTrue(result.valid());
        assertTrue(result.configuration().isModuleEnabled("watering-cans"));
        assertFalse(result.configuration().isModuleEnabled("bush-replacements"));
        assertTrue(result.configuration().isModuleEnabled("menu-icons"));
        assertEquals("en", result.configuration().language());
    }

    @Test
    void supportsAllModulesDisabledAndFallsBackForInvalidLanguage() {
        YamlConfiguration yaml = yaml("""
                lang: invalid
                modules:
                  watering-cans: false
                  bush-replacements: false
                  menu-icons: false
                """);

        GeneralConfiguration.LoadResult result = GeneralConfiguration.load(yaml);

        assertTrue(result.valid());
        assertEquals("en", result.configuration().language());
        assertTrue(result.configuration().modules().values().stream().noneMatch(Boolean::booleanValue));
        assertTrue(result.warnings().stream().anyMatch(value -> value.contains("lang")));
    }

    @Test
    void reportsEveryInvalidSwitchAndRejectsPartialGeneralConfiguration() {
        YamlConfiguration yaml = yaml("""
                lang: es
                modules:
                  watering-cans: true
                  bush-replacements: "yes"
                """);

        GeneralConfiguration.LoadResult result = GeneralConfiguration.load(yaml);

        assertFalse(result.valid());
        assertTrue(result.errors().stream().anyMatch(value -> value.contains("modules.bush-replacements")));
        assertTrue(result.errors().stream().anyMatch(value -> value.contains("modules.menu-icons")));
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