package org.potatodesigns.pyrofarmingutils.integration;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class PluginVersionTest {
    @Test
    void comparesNumericVersionPartsAndAllowsSuffixes() {
        assertTrue(PluginVersion.isAtLeast("4.0.18-beta-10", 4, 0, 18));
        assertTrue(PluginVersion.isAtLeast("1.10.0", 1, 4, 8));
        assertFalse(PluginVersion.isAtLeast("1.4.7", 1, 4, 8));
    }

    @Test
    void rejectsVersionsWithoutThreeNumericParts() {
        assertFalse(PluginVersion.isAtLeast("unknown", 1, 0, 0));
    }
}