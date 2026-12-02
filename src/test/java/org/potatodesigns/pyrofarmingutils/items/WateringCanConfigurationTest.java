package org.potatodesigns.pyrofarmingutils.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

class WateringCanConfigurationTest {
    @Test
    void loadsTheBasicCanAndDefaultsEveryVisualStateToItsMainItemWhenVariantsAreOmitted() {
        List<WateringCanDefinition> definitions = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:pyroregadera"
                    water:
                      capacity: 4
                      per-charge: 600
                """);

        WateringCanDefinition basic = definitions.getFirst();
        assertEquals("basic", basic.id());
        assertEquals(4, basic.capacity());
        assertEquals(600, basic.waterPerCharge());
        assertEquals("potatodesigns:pyroregadera", basic.visualId("empty"));
        assertEquals("potatodesigns:pyroregadera", basic.visualId("partial"));
        assertEquals("potatodesigns:pyroregadera", basic.visualId("full"));
    }

    @Test
    void acceptsDistinctVisualIdsAndKeepsDefinitionsForDifferentCanTypes() {
        List<WateringCanDefinition> definitions = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:pyroregadera"
                    water:
                      capacity: 4
                      per-charge: 600
                    visual-variants:
                      empty: "potatodesigns:pyroregadera_empty"
                      partial: "potatodesigns:pyroregadera_partial"
                      full: "potatodesigns:pyroregadera_full"
                  deluxe:
                    item: "potatodesigns:pyroregadera_deluxe"
                    water:
                      capacity: 8
                      per-charge: 900
                """);

        assertEquals(2, definitions.size());
        assertEquals(8, definitions.get(1).capacity());
        assertEquals(900, definitions.get(1).waterPerCharge());
    }

    @Test
    void acceptsSharedItemsAdderIdsWithinAndAcrossCanTypes() {
        List<WateringCanDefinition> definitions = load("""
                watering-cans:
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
                      capacity: 3
                      per-charge: 200
                    visual-variants:
                      empty: "potatodesigns:shared"
                      partial: "potatodesigns:shared"
                      full: "potatodesigns:shared"
                """);

        assertEquals(2, definitions.size());
        assertEquals(2, definitions.get(0).capacity());
        assertEquals(100, definitions.get(0).waterPerCharge());
        assertEquals(3, definitions.get(1).capacity());
        assertEquals(200, definitions.get(1).waterPerCharge());
        assertEquals("potatodesigns:shared", definitions.get(0).visualId("empty"));
        assertEquals("potatodesigns:shared", definitions.get(0).visualId("partial"));
        assertEquals("potatodesigns:shared", definitions.get(0).visualId("full"));
        assertEquals("potatodesigns:shared", definitions.get(1).visualId("empty"));
    }

    @Test
    void acceptsDuplicateVariantIdsAndAllowsMissingVisualStates() {
        WateringCanDefinition duplicateVariants = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:can"
                    water:
                      capacity: 4
                      per-charge: 100
                    visual-variants:
                      empty: "potatodesigns:can"
                      partial: "potatodesigns:can"
                      full: "potatodesigns:can"
                """).getFirst();
        assertEquals("potatodesigns:can", duplicateVariants.visualId("empty"));
        assertEquals("potatodesigns:can", duplicateVariants.visualId("partial"));
        assertEquals("potatodesigns:can", duplicateVariants.visualId("full"));

        WateringCanDefinition partial = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:can"
                    water:
                      capacity: 4
                      per-charge: 100
                    visual-variants:
                      empty: "potatodesigns:empty"
                """).getFirst();
        assertEquals("potatodesigns:empty", partial.visualId("empty"));
        assertEquals("potatodesigns:can", partial.visualId("partial"));
        assertEquals("potatodesigns:can", partial.visualId("full"));
    }

    @Test
    void warnsAndIgnoresUnknownVisualStates() {
        List<String> warnings = new ArrayList<>();
        WateringCanDefinition definition = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:can"
                    water:
                      capacity: 4
                      per-charge: 100
                    visual-variants:
                      empty: "potatodesigns:empty"
                      damaged: "potatodesigns:damaged"
                """, warnings).getFirst();

        assertEquals("potatodesigns:empty", definition.visualId("empty"));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("damaged")));
    }

    @Test
    void missingBlankOrMalformedMainItemUsesFallbackAndLogsWarning() {
        List<String> warnings = new ArrayList<>();
        WateringCanDefinition missing = load("""
                watering-cans:
                  basic:
                    water:
                      capacity: 4
                      per-charge: 600
                """, warnings).getFirst();
        assertNull(missing.itemId());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("item")));

        warnings.clear();
        WateringCanDefinition empty = load("""
                watering-cans:
                  basic:
                    item: "  "
                    water:
                      capacity: 4
                      per-charge: 600
                """, warnings).getFirst();
        assertNull(empty.itemId());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("WATER_BUCKET")));

        warnings.clear();
        WateringCanDefinition malformed = load("""
                watering-cans:
                  basic:
                    item: "not-an-id"
                    water:
                      capacity: 4
                      per-charge: 600
                """, warnings).getFirst();
        assertNull(malformed.itemId());
        assertTrue(warnings.stream().anyMatch(message -> message.contains("valid ItemsAdder ID")));
    }

    @Test
    void invalidPartialVariantIsIgnoredSoItCanFallBackToTheMainItem() {
        List<String> warnings = new ArrayList<>();
        WateringCanDefinition definition = load("""
                watering-cans:
                  basic:
                    item: "potatodesigns:can"
                    water:
                      capacity: 4
                      per-charge: 600
                    visual-variants:
                      partial: "bad-id"
                """, warnings).getFirst();

        assertEquals("potatodesigns:can", definition.visualId("partial"));
        assertTrue(warnings.stream().anyMatch(message -> message.contains("partial")));
    }

    @Test
    void rejectsNonPositiveAndFractionalWaterValues() {
        assertThrows(IllegalStateException.class, () -> load(waterConfig("0", "10")));
        assertThrows(IllegalStateException.class, () -> load(waterConfig("4", "-1")));
        assertThrows(IllegalStateException.class, () -> load(waterConfig("1.5", "10")));
    }

    @Test
    void definitionDefaultsMissingVisualVariantsToPrimaryId() {
        WateringCanDefinition definition = new WateringCanDefinition(
                "plain", "potatodesigns:plain", 1, 25, Map.of());

        assertEquals("potatodesigns:plain", definition.visualId("empty"));
        assertEquals("potatodesigns:plain", definition.visualId("full"));
    }

    @Test
    void reloadCanPrepareUpdatedDefinitionsWithoutMutatingTheActiveOnes() {
        List<WateringCanDefinition> active = load(waterConfig("4", "600"));
        List<WateringCanDefinition> candidate = load(waterConfig("6", "800"));

        assertEquals(4, active.getFirst().capacity());
        assertEquals(600, active.getFirst().waterPerCharge());
        assertEquals(6, candidate.getFirst().capacity());
        assertEquals(800, candidate.getFirst().waterPerCharge());
    }

    @Test
    void invalidReloadCandidateIsRejectedBeforeReplacingActiveDefinitions() {
        List<WateringCanDefinition> active = load(waterConfig("4", "600"));

        assertThrows(IllegalStateException.class, () -> load(waterConfig("0", "800")));
        assertEquals(4, active.getFirst().capacity());
        assertEquals(600, active.getFirst().waterPerCharge());
    }

    private static List<WateringCanDefinition> load(String text) {
        return load(text, new ArrayList<>());
    }

    private static List<WateringCanDefinition> load(String text, List<String> warnings) {
        YamlConfiguration yaml = yaml(text);
        return WateringCanConfiguration.load(yaml.getConfigurationSection("watering-cans"), warnings::add);
    }

    private static String waterConfig(String capacity, String perCharge) {
        return "watering-cans:\n"
                + "  basic:\n"
                + "    item: \"potatodesigns:can\"\n"
                + "    water:\n"
                + "      capacity: " + capacity + "\n"
                + "      per-charge: " + perCharge + "\n";
    }

    private static YamlConfiguration yaml(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(nestTypeDefinitions(text));
        } catch (org.bukkit.configuration.InvalidConfigurationException exception) {
            throw new IllegalArgumentException(exception);
        }
        return yaml;
    }

    private static String nestTypeDefinitions(String text) {
        if (text.contains("  types:")) {
            return text;
        }
        StringBuilder normalized = new StringBuilder();
        boolean insideTypes = false;
        for (String line : text.strip().split("\\R")) {
            if (line.equals("watering-cans:")) {
                normalized.append(line).append('\n').append("  types:").append('\n');
                insideTypes = true;
            } else {
                normalized.append(insideTypes && line.startsWith("  ") ? "  " + line : line).append('\n');
            }
        }
        return normalized.toString();
    }
}