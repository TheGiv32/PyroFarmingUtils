package org.potatodesigns.pyrofarmingutils.listener;

import dev.lone.itemsadder.api.Events.ItemsAdderLoadDataEvent;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.potatodesigns.pyrofarmingutils.PyroFarmingUtilsPlugin;

public final class ItemsAdderBootstrapListener implements Listener {
    private final PyroFarmingUtilsPlugin plugin;

    public ItemsAdderBootstrapListener(PyroFarmingUtilsPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onItemsAdderLoad(ItemsAdderLoadDataEvent event) {
        plugin.onItemsAdderLoaded();
    }
}