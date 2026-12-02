package org.potatodesigns.pyrofarmingutils.integration;

import dev.lone.itemsadder.api.CustomStack;
import dev.lone.itemsadder.api.ItemsAdder;
import org.bukkit.inventory.ItemStack;

public final class ItemsAdderIconResolver {
    private ItemsAdderIconResolver() {
    }

    public static boolean isReady() {
        return ItemsAdder.areItemsLoaded();
    }

    public static ItemStack resolve(String id) {
        CustomStack customStack = CustomStack.getInstance(id);
        return customStack == null ? null : customStack.getItemStack();
    }
}