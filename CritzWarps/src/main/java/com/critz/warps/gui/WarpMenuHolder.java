package com.critz.warps.gui;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

/** Marks an inventory as the warp menu and remembers what each slot does. */
public final class WarpMenuHolder implements InventoryHolder {
    private Inventory inventory;
    int page;
    final Map<Integer, String> warpSlots = new HashMap<>();
    GuiLayout layout;

    void attach(Inventory value) {
        this.inventory = value;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
