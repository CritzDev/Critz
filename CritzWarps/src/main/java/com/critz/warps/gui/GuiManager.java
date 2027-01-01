package com.critz.warps.gui;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.Messages;
import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

public final class GuiManager {
    private final Server server;
    private final ConfigManager config;
    private final Messages messages;
    private final WarpManager warps;
    private BiConsumer<Player, String> teleporter = (player, name) -> {
    };

    public GuiManager(Server server, ConfigManager config, Messages messages, WarpManager warps) {
        this.server = server;
        this.config = config;
        this.messages = messages;
        this.warps = warps;
    }

    public void onSelect(BiConsumer<Player, String> action) {
        this.teleporter = action;
    }

    public void open(Player player, int page) {
        WarpMenuHolder holder = new WarpMenuHolder();
        Inventory inventory = server.createInventory(holder, GuiLayout.SIZE,
                Messages.parse(config.get().getString("gui.title", "CritzWarps")));
        holder.attach(inventory);
        holder.page = page;
        render(player, holder);
        player.openInventory(inventory);
        messages.play(player, "menu-open");
    }

    /** Called from the next tick after a click, never inside the inventory event. */
    public void click(Player player, WarpMenuHolder holder, int slot) {
        if (menuOf(player) != holder) {
            return;
        }
        if (slot == holder.layout.close()) {
            messages.play(player, "click");
            player.closeInventory();
            return;
        }
        if (slot == holder.layout.previous() || slot == holder.layout.next()) {
            int target = holder.page + (slot == holder.layout.next() ? 1 : -1);
            if (target >= 0 && target < Pagination.pages(visible(player).size(), holder.layout.content().size())) {
                holder.page = target;
                messages.play(player, "click");
                render(player, holder);
            }
            return;
        }
        String name = holder.warpSlots.get(slot);
        if (name != null) {
            messages.play(player, "click");
            player.closeInventory();
            teleporter.accept(player, name);
        }
    }

    public void refreshAll() {
        for (Player player : server.getOnlinePlayers()) {
            WarpMenuHolder holder = menuOf(player);
            if (holder != null) {
                render(player, holder);
            }
        }
    }

    /** Reopens menus so a changed title or layout applies. */
    public void reopenAll() {
        for (Player player : server.getOnlinePlayers()) {
            WarpMenuHolder holder = menuOf(player);
            if (holder != null) {
                open(player, holder.page);
            }
        }
    }

    public void closeAll() {
        for (Player player : server.getOnlinePlayers()) {
            if (menuOf(player) != null) {
                player.closeInventory();
            }
        }
    }

    private static WarpMenuHolder menuOf(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder(false) instanceof WarpMenuHolder holder
                ? holder : null;
    }

    private List<Warp> visible(Player player) {
        boolean locked = config.get().getBoolean("gui.show-locked-warps");
        return warps.all().stream().filter(w -> locked || WarpManager.canAccess(player, w)).toList();
    }

    private void render(Player player, WarpMenuHolder holder) {
        Inventory inventory = holder.getInventory();
        holder.layout = GuiLayout.read(config.get());
        holder.warpSlots.clear();
        inventory.clear();

        ItemStack filler = item("gui.filler", Material.GRAY_STAINED_GLASS_PANE, Component.empty(), List.of());
        for (int slot = 0; slot < GuiLayout.SIZE; slot++) {
            inventory.setItem(slot, filler);
        }
        List<Integer> slots = holder.layout.content();
        List<Warp> list = visible(player);
        holder.page = Pagination.clamp(holder.page, list.size(), slots.size());
        List<Warp> shown = Pagination.page(list, holder.page, slots.size());
        for (int i = 0; i < slots.size(); i++) {
            if (i < shown.size()) {
                Warp warp = shown.get(i);
                inventory.setItem(slots.get(i), warpItem(player, warp));
                holder.warpSlots.put(slots.get(i), warp.name());
            } else {
                inventory.setItem(slots.get(i), null);
            }
        }
        if (list.isEmpty()) {
            inventory.setItem(slots.get(slots.size() / 2),
                    item("gui.empty-item", Material.PAPER, text("gui.empty-name"), List.of()));
        }

        int pages = Pagination.pages(list.size(), slots.size());
        List<Component> pageLore = List.of(text("gui.page-lore",
                Placeholder.unparsed("page", Integer.toString(holder.page + 1)),
                Placeholder.unparsed("pages", Integer.toString(pages))));
        if (holder.page > 0) {
            inventory.setItem(holder.layout.previous(),
                    item("gui.previous-item", Material.ARROW, text("gui.previous-name"), pageLore));
        }
        inventory.setItem(holder.layout.close(),
                item("gui.close-item", Material.BARRIER, text("gui.close-name"), pageLore));
        if (holder.page < pages - 1) {
            inventory.setItem(holder.layout.next(),
                    item("gui.next-item", Material.ARROW, text("gui.next-name"), pageLore));
        }
    }

    private ItemStack warpItem(Player player, Warp warp) {
        Component name = text("gui.warp-name", Placeholder.component("name", Messages.parse(warp.displayName())));
        List<Component> lore = new ArrayList<>();
        if (!warp.description().isBlank()) {
            // "|" splits a description into several lore lines.
            for (String line : warp.description().split("\\|")) {
                lore.add(text("gui.description-line",
                        Placeholder.component("description", Messages.parse(line.strip()))));
            }
            lore.add(Component.empty());
        }
        lore.add(text(WarpManager.canAccess(player, warp) ? "gui.click-line" : "gui.locked-line"));
        return stack(material(warp.icon(), Material.ENDER_PEARL), name, lore);
    }

    private Component text(String path, TagResolver... resolvers) {
        return Messages.parse(config.get().getString(path, ""), resolvers);
    }

    private ItemStack item(String path, Material fallback, Component name, List<Component> lore) {
        return stack(material(config.get().getString(path, ""), fallback), name, lore);
    }

    public static boolean isUsableIcon(String name) {
        Material material = Material.matchMaterial(name);
        return material != null && !material.isAir() && material.isItem();
    }

    private static Material material(String name, Material fallback) {
        return isUsableIcon(name) ? Material.matchMaterial(name) : fallback;
    }

    private static ItemStack stack(Material material, Component name, List<Component> lore) {
        ItemStack item = ItemStack.of(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(upright(name));
        meta.lore(lore.stream().map(GuiManager::upright).toList());
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
        item.setItemMeta(meta);
        return item;
    }

    private static Component upright(Component component) {
        return component.decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }
}
