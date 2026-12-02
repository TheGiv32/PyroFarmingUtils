package org.potatodesigns.pyrofarmingutils.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class MenuIconServiceTest {
    private static final NamespacedKey SKILL_ITEM = new NamespacedKey("pyrofarming", "skillitem");
    private static final NamespacedKey ORIGINAL_KEY = new NamespacedKey("pyrofarming", "dynamic-value");
    private static final NamespacedKey ITEMSADDER_KEY = new NamespacedKey("itemsadder", "namespace_id");
    private static final NamespacedKey PLANT_ID_KEY = new NamespacedKey("pyrofarming", "plantid");

    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void convertsEachVisualStateAndPreservesDynamicMetadataAndPdc() {
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: true
                  coal:
                    material: DIAMOND
                    custom-model-data: 101
                  coal-block:
                    material: EMERALD
                    custom-model-data: 102
                  redstone-block:
                    material: GOLD_INGOT
                    custom-model-data: 103
                  emerald-block:
                    material: NETHER_STAR
                    custom-model-data: 104
                  emerald:
                    material: AMETHYST_SHARD
                    custom-model-data: 105
                """);
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null);
        Material[] replacements = {
                Material.DIAMOND, Material.EMERALD, Material.GOLD_INGOT, Material.NETHER_STAR, Material.AMETHYST_SHARD
        };
        int[] modelData = {101, 102, 103, 104, 105};

        SkillMenuIconState[] states = SkillMenuIconState.values();
        for (int index = 0; index < states.length; index++) {
            ItemStack icon = dynamicIcon(states[index].originalMaterial());

            assertTrue(service.replace(icon));

            assertEquals(replacements[index], icon.getType());
            assertEquals(modelData[index], icon.getItemMeta().getCustomModelData());
            assertEquals("Dynamic skill", icon.getItemMeta().getDisplayName());
            assertEquals(List.of("Level: 3"), icon.getItemMeta().getLore());
            assertEquals("upgrade-3", icon.getItemMeta().getPersistentDataContainer()
                    .get(SKILL_ITEM, PersistentDataType.STRING));
            assertEquals("player-specific", icon.getItemMeta().getPersistentDataContainer()
                    .get(ORIGINAL_KEY, PersistentDataType.STRING));
        }
    }

    @Test
    void copiesItemsAdderModelAndPdcWhileKeepingPyroFarmingMetadata() {
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: true
                  coal:
                    itemsadder: "my_pack:custom_skill"
                """);
        ItemStack itemsAdderItem = new ItemStack(Material.PRISMARINE_SHARD);
        itemsAdderItem.editMeta(meta -> {
            meta.setCustomModelData(987);
            meta.getPersistentDataContainer().set(ITEMSADDER_KEY, PersistentDataType.STRING, "my_pack:custom_skill");
        });
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> {
            assertEquals("my_pack:custom_skill", id);
            return itemsAdderItem;
        });
        ItemStack icon = dynamicIcon(Material.COAL);

        assertTrue(service.replace(icon));

        assertEquals(Material.PRISMARINE_SHARD, icon.getType());
        assertEquals(987, icon.getItemMeta().getCustomModelData());
        assertEquals("Dynamic skill", icon.getItemMeta().getDisplayName());
        assertEquals(List.of("Level: 3"), icon.getItemMeta().getLore());
        assertEquals("upgrade-3", icon.getItemMeta().getPersistentDataContainer()
                .get(SKILL_ITEM, PersistentDataType.STRING));
        assertEquals("player-specific", icon.getItemMeta().getPersistentDataContainer()
                .get(ORIGINAL_KEY, PersistentDataType.STRING));
        assertEquals("my_pack:custom_skill", icon.getItemMeta().getPersistentDataContainer()
                .get(ITEMSADDER_KEY, PersistentDataType.STRING));
    }

    @Test
    void disabledConfigurationLeavesOriginalIconUnchanged() {
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: false
                  coal:
                    material: DIAMOND
                """);
        ItemStack icon = dynamicIcon(Material.COAL);
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> {
            throw new AssertionError("No ItemsAdder lookup is expected while disabled.");
        });

        assertFalse(service.replace(icon));
        assertEquals(Material.COAL, icon.getType());
    }

    @Test
    void emptyDefaultEntriesDoNotProduceWarnings() {
        List<String> warnings = new ArrayList<>();
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: false
                  coal:
                """, warnings);

        assertFalse(configuration.enabled());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void missingItemsAdderIdWarnsAndKeepsThatStateOriginal() {
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: true
                  coal:
                    itemsadder: "my_pack:missing"
                """);
        List<String> warnings = new ArrayList<>();
        MenuIconService service = MenuIconService.load(configuration, warnings::add, id -> null);
        ItemStack icon = dynamicIcon(Material.COAL);

        assertFalse(service.replace(icon));
        assertEquals(Material.COAL, icon.getType());
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("my_pack:missing"));
    }

    @Test
    void malformedItemsAdderIdIsRejectedDuringConfigurationLoad() {
        List<String> warnings = new ArrayList<>();
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: true
                  coal:
                    itemsadder: "invalid id"
                """, warnings);

        assertTrue(configuration.icons().isEmpty());
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("namespace:id"));
    }

    @Test
    void codexConfigurationIsIndependentFromSkillsMenu() {
        List<String> warnings = new ArrayList<>();
        MenuIconConfiguration configuration = configuration("""
                farm-skills-main:
                  enabled: true
                  emerald:
                    material: EMERALD_BLOCK
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    itemsadder: "my_pack:plant_locked"
                """, warnings);

        assertTrue(configuration.enabled());
        assertTrue(configuration.codexPlantsEnabled());
        assertEquals(Material.EMERALD_BLOCK, configuration.icons().get(SkillMenuIconState.EMERALD).material());
        assertEquals("my_pack:plant_locked", configuration.plantLevelRestriction().itemsAdderId());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void replacesBarrierForLockedPlantAndPreservesOriginalMetadataAndPdc() {
        MenuIconConfiguration configuration = configuration("""
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    itemsadder: "my_pack:plant_locked"
                """);
        ItemStack itemsAdderItem = new ItemStack(Material.PRISMARINE_SHARD);
        itemsAdderItem.editMeta(meta -> {
            meta.setCustomModelData(987);
            meta.getPersistentDataContainer().set(ITEMSADDER_KEY, PersistentDataType.STRING, "my_pack:plant_locked");
        });
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> itemsAdderItem, MenuIconServiceTest::isLockedPlantForTest);
        Player player = MockBukkit.getMock().addPlayer();
        player.setLevel(2);
        ItemStack barrier = plantBarrier("locked-plant");
        barrier.editMeta(meta -> {
            meta.setDisplayName("Dynamic plant");
            meta.setLore(List.of("Requires level 5", "Dynamic harvest lore"));
            meta.getPersistentDataContainer().set(ORIGINAL_KEY, PersistentDataType.STRING, "keep-me");
        });

        assertTrue(service.replacePlantLevelRestriction(player, barrier));

        assertEquals(Material.PRISMARINE_SHARD, barrier.getType());
        assertEquals(987, barrier.getItemMeta().getCustomModelData());
        assertEquals("Dynamic plant", barrier.getItemMeta().getDisplayName());
        assertEquals(List.of("Requires level 5", "Dynamic harvest lore"), barrier.getItemMeta().getLore());
        assertEquals("locked-plant", barrier.getItemMeta().getPersistentDataContainer()
                .get(PLANT_ID_KEY, PersistentDataType.STRING));
        assertEquals("keep-me", barrier.getItemMeta().getPersistentDataContainer()
                .get(ORIGINAL_KEY, PersistentDataType.STRING));
        assertEquals("my_pack:plant_locked", barrier.getItemMeta().getPersistentDataContainer()
                .get(ITEMSADDER_KEY, PersistentDataType.STRING));
    }

    @Test
    void materialAndCustomModelDataCanCustomizeCodexBarrier() {
        MenuIconConfiguration configuration = configuration("""
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    material: DIAMOND
                    custom-model-data: 1206
                """);
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null, MenuIconServiceTest::isLockedPlantForTest);
        Player player = MockBukkit.getMock().addPlayer();
        player.setLevel(1);
        ItemStack barrier = plantBarrier("locked-plant");

        assertTrue(service.replacePlantLevelRestriction(player, barrier));

        assertEquals(Material.DIAMOND, barrier.getType());
        assertEquals(1206, barrier.getItemMeta().getCustomModelData());
        assertEquals("locked-plant", barrier.getItemMeta().getPersistentDataContainer()
                .get(PLANT_ID_KEY, PersistentDataType.STRING));
    }

    @Test
    void unlockedInvalidAndUnmarkedBarriersAreLeftUntouched() {
        MenuIconConfiguration configuration = configuration("""
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    material: DIAMOND
                """);
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null, MenuIconServiceTest::isLockedPlantForTest);
        Player player = MockBukkit.getMock().addPlayer();
        player.setLevel(5);
        ItemStack unlocked = plantBarrier("locked-plant");
        ItemStack invalidId = plantBarrier("unknown-plant");
        ItemStack noId = new ItemStack(Material.BARRIER);
        ItemStack unrelatedBarrier = new ItemStack(Material.BARRIER);

        assertFalse(service.replacePlantLevelRestriction(player, unlocked));
        player.setLevel(1);
        assertFalse(service.replacePlantLevelRestriction(player, invalidId));
        assertFalse(service.replacePlantLevelRestriction(player, noId));
        assertFalse(service.replacePlantLevelRestriction(player, unrelatedBarrier));
        assertEquals(Material.BARRIER, unlocked.getType());
        assertEquals(Material.BARRIER, invalidId.getType());
        assertEquals(Material.BARRIER, noId.getType());
        assertEquals(Material.BARRIER, unrelatedBarrier.getType());
    }

    @Test
    void playerLevelsAreEvaluatedIndependentlyForSamePlant() {
        MenuIconConfiguration configuration = configuration("""
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    material: DIAMOND
                """);
        MenuIconService service = MenuIconService.load(configuration, message -> {
            throw new AssertionError(message);
        }, id -> null, MenuIconServiceTest::isLockedPlantForTest);
        Player lowerLevelPlayer = MockBukkit.getMock().addPlayer("lower");
        Player higherLevelPlayer = MockBukkit.getMock().addPlayer("higher");
        lowerLevelPlayer.setLevel(2);
        higherLevelPlayer.setLevel(5);
        ItemStack lockedForLowerPlayer = plantBarrier("locked-plant");
        ItemStack unlockedForHigherPlayer = plantBarrier("locked-plant");

        assertTrue(service.replacePlantLevelRestriction(lowerLevelPlayer, lockedForLowerPlayer));
        assertFalse(service.replacePlantLevelRestriction(higherLevelPlayer, unlockedForHigherPlayer));
        assertEquals(Material.DIAMOND, lockedForLowerPlayer.getType());
        assertEquals(Material.BARRIER, unlockedForHigherPlayer.getType());
    }

    @Test
    void codexConfigurationDisabledOrItemsAdderIdInvalidKeepsOriginalIcon() {
        MenuIconConfiguration disabled = configuration("""
                codex-plants:
                  enabled: false
                  plant-level-restriction:
                    material: DIAMOND
                """);
        List<String> warnings = new ArrayList<>();
        MenuIconConfiguration invalid = configuration("""
                codex-plants:
                  enabled: true
                  plant-level-restriction:
                    itemsadder: "invalid id"
                """, warnings);
        MenuIconService disabledService = MenuIconService.load(disabled, warnings::add, id -> null,
                MenuIconServiceTest::isLockedPlantForTest);
        MenuIconService invalidService = MenuIconService.load(invalid, warnings::add, id -> null,
                MenuIconServiceTest::isLockedPlantForTest);
        Player player = MockBukkit.getMock().addPlayer();
        player.setLevel(1);
        ItemStack disabledBarrier = plantBarrier("locked-plant");
        ItemStack invalidBarrier = plantBarrier("locked-plant");

        assertFalse(disabledService.replacePlantLevelRestriction(player, disabledBarrier));
        assertFalse(invalidService.replacePlantLevelRestriction(player, invalidBarrier));
        assertEquals(Material.BARRIER, disabledBarrier.getType());
        assertEquals(Material.BARRIER, invalidBarrier.getType());
        assertEquals(1, warnings.size());
        assertTrue(warnings.getFirst().contains("namespace:id"));
    }

    private static ItemStack plantBarrier(String plantId) {
        ItemStack item = new ItemStack(Material.BARRIER);
        item.editMeta(meta -> meta.getPersistentDataContainer().set(PLANT_ID_KEY, PersistentDataType.STRING, plantId));
        return item;
    }

    private static boolean isLockedPlantForTest(Player player, ItemStack item) {
        if (item.getType() != Material.BARRIER || !item.hasItemMeta()) {
            return false;
        }
        String plantId = item.getItemMeta().getPersistentDataContainer().get(PLANT_ID_KEY, PersistentDataType.STRING);
        return "locked-plant".equals(plantId) && player.getLevel() < 5;
    }

    private static ItemStack dynamicIcon(Material material) {
        ItemStack item = new ItemStack(material);
        item.editMeta(meta -> {
            meta.setDisplayName("Dynamic skill");
            meta.setLore(List.of("Level: 3"));
            meta.getPersistentDataContainer().set(SKILL_ITEM, PersistentDataType.STRING, "upgrade-3");
            meta.getPersistentDataContainer().set(ORIGINAL_KEY, PersistentDataType.STRING, "player-specific");
        });
        return item;
    }

    private static MenuIconConfiguration configuration(String yaml) {
        return configuration(yaml, new ArrayList<>());
    }

    private static MenuIconConfiguration configuration(String yaml, List<String> warnings) {
        YamlConfiguration config = new YamlConfiguration();
        try {
            config.loadFromString(yaml);
        } catch (org.bukkit.configuration.InvalidConfigurationException exception) {
            throw new AssertionError(exception);
        }
        return MenuIconConfiguration.load(config, warnings::add);
    }
}