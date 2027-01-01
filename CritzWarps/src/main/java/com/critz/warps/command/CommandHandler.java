package com.critz.warps.command;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.LocationData;
import com.critz.warps.config.Messages;
import com.critz.warps.gui.GuiManager;
import com.critz.warps.spawn.SpawnManager;
import com.critz.warps.teleport.TeleportManager;
import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public final class CommandHandler implements CommandExecutor {
    public static final String ADMIN = "critzwarps.admin";

    private final ConfigManager config;
    private final Messages messages;
    private final SpawnManager spawn;
    private final WarpManager warps;
    private final TeleportManager teleports;
    private final GuiManager gui;
    private final Supplier<String> reload;
    private final String version;
    private final Logger logger;
    private final Predicate<String> iconCheck;

    public CommandHandler(ConfigManager config, Messages messages, SpawnManager spawn, WarpManager warps,
                          TeleportManager teleports, GuiManager gui, Supplier<String> reload, String version,
                          Logger logger, Predicate<String> iconCheck) {
        this.config = config;
        this.messages = messages;
        this.spawn = spawn;
        this.warps = warps;
        this.teleports = teleports;
        this.gui = gui;
        this.reload = reload;
        this.version = version;
        this.logger = logger;
        this.iconCheck = iconCheck;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        switch (command.getName().toLowerCase(Locale.ROOT)) {
            case "spawn" -> spawnCommand(sender);
            case "setspawn" -> setSpawn(sender);
            case "warp" -> warpCommand(sender, args);
            case "warps" -> openMenu(sender);
            case "setwarp" -> setWarp(sender, args);
            case "delwarp" -> deleteWarp(sender, args);
            case "critzwarps" -> admin(sender, args);
            default -> {
                return false;
            }
        }
        return true;
    }

    private boolean allowed(CommandSender sender, String permission) {
        if (sender.hasPermission(ADMIN) || sender.hasPermission(permission)) {
            return true;
        }
        messages.send(sender, "no-permission");
        return false;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        messages.send(sender, "player-only");
        return null;
    }

    private void usage(CommandSender sender, String usage) {
        messages.send(sender, "usage", Placeholder.unparsed("usage", usage));
    }

    private static TagResolver warpName(String name) {
        return Placeholder.unparsed("warp", name);
    }

    private void spawnCommand(CommandSender sender) {
        Player player = player(sender);
        if (player == null || !allowed(sender, "critzwarps.spawn")) {
            return;
        }
        LocationData target = spawn.spawn();
        if (!config.get().getBoolean("spawn.manual-enabled")) {
            messages.send(sender, "spawn-disabled");
        } else if (target == null) {
            messages.send(sender, "spawn-not-set");
        } else {
            teleports.request(player, target, Component.text("spawn"),
                    () -> player.hasPermission(ADMIN) || player.hasPermission("critzwarps.spawn"));
        }
    }

    private void setSpawn(CommandSender sender) {
        Player player = player(sender);
        if (player == null || !allowed(sender, ADMIN)) {
            return;
        }
        try {
            spawn.setSpawn(player.getLocation());
            messages.send(sender, "spawn-set");
        } catch (Exception e) {
            logger.log(Level.SEVERE, "Could not save spawn", e);
            messages.send(sender, "save-failed");
        }
    }

    private void warpCommand(CommandSender sender, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("list")) {
            list(sender);
            return;
        }
        if (args.length != 1) {
            usage(sender, "/warp <name|list>");
            return;
        }
        Player player = player(sender);
        if (player != null) {
            teleportToWarp(player, args[0]);
        }
    }

    /** Shared by /warp and the menu, so both apply identical checks. */
    public void teleportToWarp(Player player, String name) {
        if (!allowed(player, "critzwarps.warp")) {
            return;
        }
        Warp warp = warps.get(name);
        if (warp == null) {
            messages.send(player, "warp-unknown", warpName(name));
        } else if (!WarpManager.canAccess(player, warp)) {
            messages.send(player, "no-permission");
        } else {
            teleports.request(player, warp.location(), Messages.parse(warp.displayName()), () -> {
                Warp current = warps.get(warp.name());
                return current != null && WarpManager.canAccess(player, current)
                        && (player.hasPermission(ADMIN) || player.hasPermission("critzwarps.warp"));
            });
        }
    }

    private void openMenu(CommandSender sender) {
        if (!(sender instanceof Player player)) {
            list(sender);
        } else if (allowed(sender, "critzwarps.warps")) {
            gui.open(player, 0);
        }
    }

    private void list(CommandSender sender) {
        if (!allowed(sender, "critzwarps.warps")) {
            return;
        }
        List<Warp> visible = warps.all().stream().filter(w -> WarpManager.canAccess(sender, w)).toList();
        if (visible.isEmpty()) {
            messages.send(sender, "no-warps");
            return;
        }
        messages.send(sender, "warp-list", Placeholder.unparsed("count", Integer.toString(visible.size())),
                Placeholder.unparsed("list", visible.stream().map(Warp::name).collect(Collectors.joining(", "))));
    }

    private void setWarp(CommandSender sender, String[] args) {
        Player player = player(sender);
        if (player == null || !allowed(sender, ADMIN)) {
            return;
        }
        if (args.length != 1) {
            usage(sender, "/setwarp <name>");
            return;
        }
        if (!WarpManager.isValidName(args[0])) {
            messages.send(sender, "invalid-name");
            return;
        }
        String name = WarpManager.normalize(args[0]);
        Warp existing = warps.get(name);
        LocationData location = LocationData.of(player.getLocation());
        Warp warp = existing != null ? existing.withLocation(location)
                : new Warp(name, args[0], "", config.get().getString("warps.default-icon", "ENDER_PEARL"),
                config.get().getBoolean("warps.require-permission-by-default"), location);
        save(sender, warp, existing == null ? "warp-created" : "warp-updated");
    }

    private void save(CommandSender sender, Warp warp, String success) {
        try {
            warps.put(warp);
            messages.send(sender, success, warpName(warp.name()));
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not save warps.yml", e);
            messages.send(sender, "save-failed");
        }
    }

    private void deleteWarp(CommandSender sender, String[] args) {
        if (!allowed(sender, ADMIN)) {
            return;
        }
        if (args.length != 1) {
            usage(sender, "/delwarp <name>");
            return;
        }
        try {
            messages.send(sender, warps.delete(args[0]) ? "warp-deleted" : "warp-unknown", warpName(args[0]));
        } catch (IOException e) {
            logger.log(Level.SEVERE, "Could not save warps.yml", e);
            messages.send(sender, "save-failed");
        }
    }

    private void admin(CommandSender sender, String[] args) {
        if (!allowed(sender, ADMIN)) {
            return;
        }
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                String error = reload.get();
                if (error == null) {
                    messages.send(sender, "reloaded");
                } else {
                    messages.send(sender, "reload-failed", Placeholder.unparsed("error", error));
                }
            }
            case "info" -> {
                LocationData s = spawn.spawn();
                String where = s == null ? "not set" : String.format(Locale.ROOT, "%s %.1f %.1f %.1f",
                        s.world(), s.x(), s.y(), s.z());
                messages.send(sender, "info", Placeholder.unparsed("version", version),
                        Placeholder.unparsed("count", Integer.toString(warps.all().size())),
                        Placeholder.unparsed("spawn", where));
            }
            case "list" -> list(sender);
            case "seticon", "setdisplayname", "setdescription", "setpermission" -> edit(sender, sub, args);
            default -> usage(sender,
                    "/critzwarps <reload|info|list|seticon|setdisplayname|setdescription|setpermission>");
        }
    }

    private void edit(CommandSender sender, String sub, String[] args) {
        if (args.length < 3) {
            usage(sender, "/critzwarps " + sub + " <warp> <value>");
            return;
        }
        Warp warp = warps.get(args[1]);
        if (warp == null) {
            messages.send(sender, "warp-unknown", warpName(args[1]));
            return;
        }
        String value = String.join(" ", Arrays.copyOfRange(args, 2, args.length));
        Warp updated;
        switch (sub) {
            case "seticon" -> {
                if (!iconCheck.test(value)) {
                    messages.send(sender, "invalid-material", Placeholder.unparsed("value", value));
                    return;
                }
                updated = warp.withIcon(value.toUpperCase(Locale.ROOT).replace("MINECRAFT:", ""));
            }
            case "setdisplayname" -> updated = warp.withDisplayName(value);
            case "setdescription" -> updated = warp.withDescription(value.equalsIgnoreCase("none") ? "" : value);
            default -> {
                if (!value.equalsIgnoreCase("true") && !value.equalsIgnoreCase("false")) {
                    messages.send(sender, "invalid-boolean");
                    return;
                }
                updated = warp.withPermissionRequired(Boolean.parseBoolean(value));
            }
        }
        save(sender, updated, "warp-changed");
    }
}
