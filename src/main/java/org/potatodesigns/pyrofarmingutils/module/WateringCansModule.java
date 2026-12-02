package org.potatodesigns.pyrofarmingutils.module;

import java.util.List;
import java.util.function.Consumer;
import org.bukkit.event.HandlerList;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.potatodesigns.pyrofarmingutils.integration.PyroFarming132Adapter;
import org.potatodesigns.pyrofarmingutils.items.ItemsAdderWateringCans;
import org.potatodesigns.pyrofarmingutils.items.WateringCanConfiguration;
import org.potatodesigns.pyrofarmingutils.items.WateringCanDefinition;
import org.potatodesigns.pyrofarmingutils.listener.WateringCanListener;
import org.potatodesigns.pyrofarmingutils.message.MessageService;

public final class WateringCansModule implements AutoCloseable {
    private final JavaPlugin plugin;
    private final List<WateringCanDefinition> definitions;
    private final ItemsAdderWateringCans items;
    private final WateringCanListener listener;
    private boolean started;

    private WateringCansModule(JavaPlugin plugin, List<WateringCanDefinition> definitions,
                               ItemsAdderWateringCans items, WateringCanListener listener) {
        this.plugin = plugin;
        this.definitions = List.copyOf(definitions);
        this.items = items;
        this.listener = listener;
    }

    public static WateringCansModule prepare(JavaPlugin plugin,
                                             org.bukkit.configuration.ConfigurationSection configuration,
                                             PyroFarming132Adapter farming,
                                             MessageService messages,
                                             Consumer<String> warning) {
        if (farming == null) {
            throw new IllegalStateException("PyroFarming 1.3.2 and PyroLib are required by the watering-cans module.");
        }
        if (!ItemsAdderWateringCans.areItemsLoaded()) {
            throw new IllegalStateException("ItemsAdder has not finished loading custom items.");
        }
        List<WateringCanDefinition> definitions = WateringCanConfiguration.load(configuration, warning);
        ItemsAdderWateringCans items = ItemsAdderWateringCans.load(plugin, definitions, warning);
        WateringCanListener listener = new WateringCanListener(plugin, items, farming, messages);
        return new WateringCansModule(plugin, definitions, items, listener);
    }

    public void start() {
        if (!started) {
            started = true;
            plugin.getServer().getPluginManager().registerEvents(listener, plugin);
        }
    }

    public ItemsAdderWateringCans items() {
        return items;
    }

    public ItemStack createCommandItem(String typeId) {
        return items.create(typeId, 0);
    }

    public List<String> typeIds() {
        return definitions.stream().map(WateringCanDefinition::id).toList();
    }

    public void updateMessages(MessageService messages) {
        listener.updateMessages(messages);
    }

    @Override
    public void close() {
        if (started) {
            HandlerList.unregisterAll(listener);
            started = false;
        }
        listener.close();
    }
}