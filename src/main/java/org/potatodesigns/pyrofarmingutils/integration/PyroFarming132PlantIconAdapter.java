package org.potatodesigns.pyrofarmingutils.integration;

import java.util.Optional;
import java.util.function.Consumer;
import me.PyroFarming.Main;
import me.PyroFarming.g.g.b;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

public final class PyroFarming132PlantIconAdapter {
    private static final String FARMING_VERSION = "1.3.2";

    private final Main pyroFarming;
    private final NamespacedKey plantIdKey;
    private final Consumer<String> warning;
    private boolean apiWarningLogged;

    private PyroFarming132PlantIconAdapter(Main pyroFarming, Consumer<String> warning) {
        this.pyroFarming = pyroFarming;
        this.warning = warning;
        plantIdKey = b.k();
        if (pyroFarming.c() == null) {
            throw new IllegalStateException("The public PyroFarming plant registry is unavailable.");
        }
    }

    public static boolean isCompatible(Plugin plugin) {
        return plugin != null && plugin.isEnabled()
                && isCompatibleVersion(plugin.getDescription().getVersion());
    }

    public static boolean isCompatibleVersion(String version) {
        return FARMING_VERSION.equals(version);
    }

    public static Optional<PyroFarming132PlantIconAdapter> create(Plugin plugin, Consumer<String> warning) {
        if (!isCompatible(plugin)) {
            return Optional.empty();
        }
        if (!(plugin instanceof Main pyroFarming)) {
            warning.accept("PyroFarming reports a compatible version, but its public API is unavailable; "
                    + "Codex BARRIER icons will remain unchanged.");
            return Optional.empty();
        }
        try {
            return Optional.of(new PyroFarming132PlantIconAdapter(pyroFarming, warning));
        } catch (RuntimeException | LinkageError exception) {
            warning.accept("Could not initialize the typed PyroFarming 1.3.2 adapter; "
                    + "Codex BARRIER icons will remain unchanged. " + errorDescription(exception));
            return Optional.empty();
        }
    }

    public boolean hasPlantId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) {
            return false;
        }
        try {
            return item.getItemMeta().getPersistentDataContainer().has(plantIdKey, PersistentDataType.STRING);
        } catch (RuntimeException | LinkageError exception) {
            warnApiFailure(exception);
            return false;
        }
    }

    public boolean isLevelRestricted(Player player, ItemStack item) {
        if (player == null || item == null || item.getType() != Material.BARRIER || !hasPlantId(item)) {
            return false;
        }
        try {
            Optional<b> plant = b.a(item);
            return plant.isPresent() && pyroFarming.c().c(player).i() < plant.get().i();
        } catch (RuntimeException | LinkageError exception) {
            warnApiFailure(exception);
            return false;
        }
    }

    private void warnApiFailure(Throwable exception) {
        if (!apiWarningLogged) {
            apiWarningLogged = true;
            warning.accept("The typed PyroFarming 1.3.2 API failed; remaining BARRIER icons will be kept. "
                    + errorDescription(exception));
        }
    }

    private static String errorDescription(Throwable exception) {
        String message = exception.getMessage();
        return message == null || message.isBlank() ? exception.getClass().getSimpleName() : message;
    }
}