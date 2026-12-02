package org.potatodesigns.pyrofarmingutils.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.StringReader;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class BushFruitReplacementConfigurationTest {
    @Test
    void replacementIsDisabledWhenConfigurationIsMissing() {
        BushFruitReplacementConfiguration configuration = BushFruitReplacementConfiguration.load(null);

        assertFalse(configuration.enabled());
        assertTrue(configuration.customModelData().isEmpty());
    }

    @Test
    void acceptsAnEmptyDefaultModelMap() {
        BushFruitReplacementConfiguration configuration = load("""
                fruit-replacement:
                  enabled: false
                  custom-model-data: {}
                """);

        assertFalse(configuration.enabled());
        assertTrue(configuration.customModelData().isEmpty());
    }

    @Test
    void loadsCustomModelDataForFruitIds() {
        BushFruitReplacementConfiguration configuration = load("""
                fruit-replacement:
                  enabled: true
                  custom-model-data:
                    blackberry: 1201
                    blueberry: 1202
                """);

        assertTrue(configuration.enabled());
        assertEquals(Map.of("blackberry", 1201, "blueberry", 1202), configuration.customModelData());
        assertEquals(1202, configuration.modelDataFor("blueberry"));
        assertNull(configuration.modelDataFor("unknown-fruit"));
    }

    @Test
    void rejectsNonBooleanToggleAndInvalidCustomModelData() {
        assertThrows(IllegalStateException.class, () -> load("""
                fruit-replacement:
                  enabled: yes-please
                """));
        assertThrows(IllegalStateException.class, () -> load("""
                fruit-replacement:
                  custom-model-data:
                    blackberry: 0
                """));
        assertThrows(IllegalStateException.class, () -> load("""
                fruit-replacement:
                  custom-model-data:
                    blackberry: 12.5
                """));
    }

    private static BushFruitReplacementConfiguration load(String yamlText) {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(new StringReader(yamlText));
        return BushFruitReplacementConfiguration.load(yaml.getConfigurationSection("fruit-replacement"));
    }
}