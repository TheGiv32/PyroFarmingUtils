package org.potatodesigns.pyrofarmingutils.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

class PyroFarming132PlantIconAdapterTest {
    @BeforeEach
    void startServer() {
        MockBukkit.mock();
    }

    @AfterEach
    void stopServer() {
        MockBukkit.unmock();
    }

    @Test
    void missingPyroFarmingReturnsUnavailableAdapter() {
        List<String> warnings = new ArrayList<>();

        assertFalse(PyroFarming132PlantIconAdapter.isCompatible(null));
        assertTrue(PyroFarming132PlantIconAdapter.create(null, warnings::add).isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void incompatiblePyroFarmingVersionIsRejectedWithoutLoadingItsApi() {
        Plugin plugin = MockBukkit.createMockPlugin();
        List<String> warnings = new ArrayList<>();

        assertFalse(PyroFarming132PlantIconAdapter.isCompatibleVersion("1.3.1"));
        assertFalse(PyroFarming132PlantIconAdapter.isCompatible(plugin));
        assertTrue(PyroFarming132PlantIconAdapter.create(plugin, warnings::add).isEmpty());
        assertTrue(warnings.isEmpty());
    }

    @Test
    void onlyTheVerifiedPyroFarmingVersionIsSupported() {
        assertTrue(PyroFarming132PlantIconAdapter.isCompatibleVersion("1.3.2"));
        assertFalse(PyroFarming132PlantIconAdapter.isCompatibleVersion("1.3.2-beta"));
        assertFalse(PyroFarming132PlantIconAdapter.isCompatibleVersion("1.3.3"));
    }
}