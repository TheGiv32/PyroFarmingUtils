package org.potatodesigns.pyrofarmingutils.module;

import org.bukkit.event.HandlerList;
import org.bukkit.plugin.java.JavaPlugin;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.items.BushFruitReplacementConfiguration;
import org.potatodesigns.pyrofarmingutils.listener.BushFruitReplacementListener;

public final class BushReplacementsModule implements AutoCloseable {
    private final JavaPlugin plugin;
    private final BushFruitReplacementConfiguration configuration;
    private final BushFruitReplacementListener listener;
    private boolean started;

    private BushReplacementsModule(JavaPlugin plugin, BushFruitReplacementConfiguration configuration,
                                   BushFruitReplacementListener listener) {
        this.plugin = plugin;
        this.configuration = configuration;
        this.listener = listener;
    }

    public static BushReplacementsModule prepare(JavaPlugin plugin,
                                                 org.bukkit.configuration.ConfigurationSection section,
                                                 PyroFarming132Adapter farming) {
        BushFruitReplacementConfiguration configuration = BushFruitReplacementConfiguration.load(section);
        if (!configuration.enabled()) {
            return new BushReplacementsModule(plugin, configuration, null);
        }
        if (farming == null) {
            throw new IllegalStateException("PyroFarming 1.3.2 and PyroLib are required by bush replacements.");
        }
        BushFruitReplacementListener listener = new BushFruitReplacementListener(plugin, farming, configuration);
        return new BushReplacementsModule(plugin, configuration, listener);
    }

    public void start() {
        if (listener != null && !started) {
            started = true;
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        }
    }

    public BushFruitReplacementConfiguration configuration() {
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