package com.critz.warps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.critz.warps.gui.GuiLayout;
import com.critz.warps.gui.Pagination;
import com.critz.warps.gui.WarpMenuHolder;
import com.critz.warps.listener.GuiListener;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.InventoryView;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GuiTest {
    @Test
    void paginationCoversEveryItemOnce() {
        List<Integer> items = IntStream.range(0, 61).boxed().toList();
        assertEquals(3, Pagination.pages(items.size(), 28));
        assertEquals(28, Pagination.page(items, 0, 28).size());
        assertEquals(List.of(56, 57, 58, 59, 60), Pagination.page(items, 2, 28));
        assertEquals(2, Pagination.clamp(99, items.size(), 28));
        assertEquals(1, Pagination.pages(0, 28));
        assertTrue(Pagination.page(List.of(), 0, 28).isEmpty());
    }

    @Test
    void layoutNeverOverlapsButtons(@TempDir Path folder) throws Exception {
        var config = Fakes.config(folder).get();
        config.set("gui.content-slots", List.of(1, 1, 48, 99, -1));
        config.set("gui.previous-slot", 49);
        GuiLayout layout = GuiLayout.read(config);
        assertEquals(List.of(1), layout.content());
        assertEquals(48, layout.previous());
        assertEquals(49, layout.close());
    }

    private static InventoryClickEvent click(InventoryHolder holder, ClickType type, int slot) {
        Inventory top = Fakes.fake(Inventory.class, Map.of("getHolder", a -> holder, "getSize", a -> 54));
        InventoryView view = Fakes.fake(InventoryView.class, Map.of("getTopInventory", a -> top));
        return new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, slot, type, InventoryAction.NOTHING);
    }

    @Test
    void everyClickTypeIsBlockedInBothInventories() {
        GuiListener listener = new GuiListener(null, new Fakes.FakeScheduler());
        for (ClickType type : ClickType.values()) {
            for (int slot : new int[]{0, 60, -999}) {
                InventoryClickEvent event = click(new WarpMenuHolder(), type, slot);
                if (type == ClickType.NUMBER_KEY) {
                    continue; // needs the hotbar constructor, covered by the same unconditional cancel
                }
                listener.onClick(event);
                assertTrue(event.isCancelled(), type + " " + slot);
            }
        }
    }

    @Test
    void numberKeySwapIsBlocked() {
        Inventory top = Fakes.fake(Inventory.class, Map.of("getHolder", a -> new WarpMenuHolder()));
        InventoryView view = Fakes.fake(InventoryView.class, Map.of("getTopInventory", a -> top));
        InventoryClickEvent event = new InventoryClickEvent(view, InventoryType.SlotType.CONTAINER, 10,
                ClickType.NUMBER_KEY, InventoryAction.HOTBAR_SWAP, 3);
        new GuiListener(null, new Fakes.FakeScheduler()).onClick(event);
        assertTrue(event.isCancelled());
    }

    @Test
    void otherInventoriesAreUntouched() {
        InventoryClickEvent event = click(null, ClickType.SHIFT_LEFT, 0);
        new GuiListener(null, new Fakes.FakeScheduler()).onClick(event);
        assertFalse(event.isCancelled());
    }
}
