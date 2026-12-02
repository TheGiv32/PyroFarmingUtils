package org.potatodesigns.pyrofarmingutils.module;

import java.util.function.Consumer;
import org.bukkit.event.HandlerList;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;
import org.potatodesigns.pyrofarmingutils.integration.ItemsAdderIconResolver;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132PlantIconAdapter;
import org.potatodesigns.pyrofarmingutils.items.MenuIconConfiguration;
import org.potatodesigns.pyrofarmingutils.items.MenuIconService;
import org.potatodesigns.pyrofarmingutils.listener.SkillMenuIconListener;

public final class MenuIconsModule implements AutoCloseable {
    private final JavaPlugin plugin;
    private final MenuIconConfiguration configuration;
    private final SkillMenuIconListener listener;
    private boolean started;

    private MenuIconsModule(JavaPlugin plugin, MenuIconConfiguration configuration,
                            SkillMenuIconListener listener) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.listener = listener;
    }

    public static MenuIconsModule prepare(JavaPlugin plugin,
                                          org.bukkit.configuration.ConfigurationSection section,
                                          Consumer<String> warning) {
        MenuIconConfiguration configuration = MenuIconConfiguration.load(section, warning);
        if (!configuration.hasCustomizations()) {
            return new MenuIconsModule(plugin, configuration, null);
        }
        boolean itemsAdderAvailable = false;
        if (configuration.requiresItemsAdder()) {
            Plugin itemsAdder = plugin.getServer().getPluginManager().getPlugin("ItemsAdder");
            if (itemsAdder != null && itemsAdder.isEnabled()) {
                try {
                    itemsAdderAvailable = ItemsAdderIconResolver.isReady();
                } catch (LinkageError error) {
                    warning.accept("ItemsAdder's icon API is unavailable; configured ItemsAdder icons will remain unchanged.");
                }
            }
            if (!itemsAdderAvailable) {
                warning.accept("ItemsAdder is unavailable or has not finished loading; configured ItemsAdder icons will remain unchanged.");
            }
        }

        PyroFarming132PlantIconAdapter plantAdapter = null;
        if (configuration.codexPlantsEnabled() && configuration.plantLevelRestriction() != null) {
            Plugin farming = plugin.getServer().getPluginManager().getPlugin("PyroFarming");
            try {
                plantAdapter = PyroFarming132PlantIconAdapter.create(farming, warning).orElse(null);
            } catch (LinkageError error) {
                warning.accept("PyroFarming's typed plant API is unavailable; Codex BARRIER icons will remain unchanged.");
            }
        }
        MenuIconService service = MenuIconService.load(configuration, warning,
                itemsAdderAvailable ? ItemsAdderIconResolver::resolve : id -> null,
                plantAdapter == null ? null : plantAdapter::isLevelRestricted);
        if (!service.hasSkillIcons() && !service.hasPlantLevelRestrictionIcon()) {
            return new MenuIconsModule(plugin, configuration, null);
        }
        SkillMenuIconListener listener = new SkillMenuIconListener(plugin, service);
        return new MenuIconsModule(plugin, configuration, listener);
    }

    public void start() {
        if (listener != null && !started) {
            started = true;
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        }
    }

    public MenuIconConfiguration configuration() {
        return configuration;
    }

    @Override
    public void close() {
        if (started) {
            HandlerList.unregisterAll(listener);
            listener.close();
            started = false;
        }
    }
}