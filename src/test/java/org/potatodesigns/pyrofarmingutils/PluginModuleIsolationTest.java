package org.potatodesigns.pyrofarmingutils;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Handler;
import java.util.logging.LogRecord;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class PluginModuleIsolationTest {
    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void pluginStaysEnabledWithoutOptionalDependenciesAndSkipsDisabledModuleFiles() throws IOException {
        PyroFarmingUtilsPlugin plugin = MockBukkit.load(PyroFarmingUtilsPlugin.class);
        assertTrue(plugin.isEnabled());

        Files.writeString(plugin.getDataFolder().toPath().resolve("config.yml"), """
                lang: en
                modules:
                  watering-cans: false
                  bush-replacements: false
                  menu-icons: false
                """);
        for (String file : List.of("watering-cans.yml", "bush-replacements.yml", "menu-icons.yml")) {
            Files.writeString(plugin.getDataFolder().toPath().resolve("modules").resolve(file), "invalid: [yaml");
        }

        List<String> diagnostics = new ArrayList<>();
        Handler handler = new Handler() {
            @Override
            public void publish(LogRecord record) {
                diagnostics.add(record.getMessage());
            }

            @Override
            public void flush() {
            }

            @Override
            public void close() {
            }
        };
        plugin.getLogger().addHandler(handler);
        Player player = MockBukkit.getMock().addPlayer();
        boolean dispatched = Bukkit.dispatchCommand(player, "pyrofarmingutils reload");
        plugin.getLogger().removeHandler(handler);

        assertTrue(dispatched);
        assertTrue(plugin.isEnabled());
        assertFalse(diagnostics.stream().anyMatch(message -> message.contains("modules/watering-cans.yml")));
        assertFalse(diagnostics.stream().anyMatch(message -> message.contains("modules/bush-replacements.yml")));
        assertFalse(diagnostics.stream().anyMatch(message -> message.contains("modules/menu-icons.yml")));
    }
}