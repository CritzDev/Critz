package com.critz.warps.listener;

import com.critz.warps.gui.GuiManager;
import com.critz.warps.gui.WarpMenuHolder;
import com.critz.warps.util.Scheduler;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;

/**
 * While the warp menu is open every click and drag is denied, in both inventories. That covers
 * shift-clicks, number keys, off-hand swaps, double-click collection, drops and creative clicks.
 */
public final class GuiListener implements Listener {
    private final GuiManager gui;
    private final Scheduler scheduler;

    public GuiListener(GuiManager gui, Scheduler scheduler) {
        this.gui = gui;
        this.scheduler = scheduler;
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder(false) instanceof WarpMenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        ClickType type = event.getClick();
        int slot = event.getRawSlot();
        if (event.getWhoClicked() instanceof Player player && slot >= 0
                && slot < event.getView().getTopInventory().getSize()
                && (type == ClickType.LEFT || type == ClickType.RIGHT || type == ClickType.SHIFT_LEFT)) {
            scheduler.later(() -> gui.click(player, holder, slot), 1L);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof WarpMenuHolder) {
            event.setCancelled(true);
        }
    }

    /** Re-applies the cancel in case another plugin reverted it. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void enforceClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder(false) instanceof WarpMenuHolder) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void enforceDrag(InventoryDragEvent event) {
        onDrag(event);
    }
}
