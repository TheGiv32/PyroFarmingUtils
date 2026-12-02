package org.potatodesigns.pyrofarmingutils.listener;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;

class BushFruitReplacementRuntimeTest {
    @Test
    void reloadCanEnableAndDisableReplacementImmediately() {
        Fixture fixture = fixture(configuration(false, "blackberry: 1201"));

        fixture.runtime.apply(configuration(true, "blackberry: 1201"));
        assertTrue(fixture.runtime.configuration().enabled());

        fixture.runtime.apply(configuration(false, "blackberry: 1201"));
        assertFalse(fixture.runtime.configuration().enabled());
    }

    @Test
    void reloadAppliesChangedCustomModelData() {
        Fixture fixture = fixture(configuration(true, "blackberry: 1201"));

        fixture.runtime.apply(configuration(true, "blackberry: 2201"));

        assertEquals(2201, fixture.runtime.configuration().modelDataFor("blackberry"));
    }

    @Test
    void reloadAddsAndRemovesFruitReplacements() {
        Fixture fixture = fixture(configuration(true, "blackberry: 1201"));

        fixture.runtime.apply(configuration(true, "blackberry: 1201\nblueberry: 1202"));
        assertEquals(1202, fixture.runtime.configuration().modelDataFor("blueberry"));

        fixture.runtime.apply(configuration(true, "blueberry: 1202"));
        assertNull(fixture.runtime.configuration().modelDataFor("blackberry"));
        assertEquals(1202, fixture.runtime.configuration().modelDataFor("blueberry"));
    }

    @Test
    void invalidCandidateKeepsTheActiveConfiguration() {
        Fixture fixture = fixture(configuration(true, "blackberry: 1201"));
        BushFruitReplacementConfiguration active = fixture.runtime.configuration();

        assertThrows(IllegalStateException.class, () -> fixture.runtime.apply(
                configuration(true, "blackberry: 0")));

        assertSame(active, fixture.runtime.configuration());
        assertEquals(1201, fixture.runtime.configuration().modelDataFor("blackberry"));
    }

    @Test
    void repeatedReloadsKeepOneRegisteredListenerInstance() {
        Fixture fixture = fixture(configuration(false, ""));

        fixture.runtime.registerOnce();
        fixture.runtime.apply(configuration(true, "blackberry: 1201"));
        fixture.runtime.apply(configuration(false, ""));
        fixture.runtime.registerOnce();

        assertEquals(1, fixture.registeredListeners.size());
        assertSame(fixture.listener, fixture.registeredListeners.getFirst());
    }

    private static Fixture fixture(BushFruitReplacementConfiguration initialConfiguration) {
        List<BushFruitReplacementListener> registeredListeners = new ArrayList<>();
        BushFruitReplacementListener listener = new BushFruitReplacementListener(null, null, initialConfiguration);
        BushFruitReplacementRuntime runtime = new BushFruitReplacementRuntime(listener, registeredListeners::add);
        runtime.registerOnce();
        return new Fixture(listener, runtime, registeredListeners);
    }

    private static BushFruitReplacementConfiguration configuration(boolean enabled, String mappings) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString("fruit-replacement:\n"
                    + "  enabled: " + enabled + "\n"
                    + (mappings.isEmpty()
                            ? "  custom-model-data: {}\n"
                            : "  custom-model-data:\n" + indent(mappings)));
        } catch (InvalidConfigurationException exception) {
            throw new IllegalArgumentException(exception);
        }
        return BushFruitReplacementConfiguration.load(yaml.getConfigurationSection("fruit-replacement"));
    }

    private static String indent(String mappings) {
        return "    " + mappings.replace("\n", "\n    ") + "\n";
    }

    private record Fixture(BushFruitReplacementListener listener,
                           BushFruitReplacementRuntime runtime,
                           List<BushFruitReplacementListener> registeredListeners) {
    }
}