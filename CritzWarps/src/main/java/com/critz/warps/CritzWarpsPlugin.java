package com.critz.warps;

import com.critz.warps.command.CommandHandler;
import com.critz.warps.command.TabCompletion;
import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.Messages;
import com.critz.warps.gui.GuiManager;
import com.critz.warps.listener.GuiListener;
import com.critz.warps.listener.PlayerListener;
import com.critz.warps.spawn.SpawnManager;
import com.critz.warps.teleport.TeleportManager;
import com.critz.warps.util.BukkitSchedulerAdapter;
import com.critz.warps.util.Scheduler;
import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.logging.Level;
import org.bukkit.Material;
import org.bukkit.command.PluginCommand;
import org.bukkit.permissions.Permission;
import org.bukkit.permissions.PermissionDefault;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class CritzWarpsPlugin extends JavaPlugin {
    private ConfigManager config;
    private WarpManager warps;
    private TeleportManager teleports;
    private GuiManager gui;

    @Override
    public void onEnable() {
        saveDefaults();
        config = new ConfigManager(getDataFolder().toPath(), () -> getResource("config.yml"));
        warps = new WarpManager(getDataFolder().toPath(), getLogger());
        try {
            config.reload();
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "config.yml is invalid; disabling CritzWarps", e);
            getServer().getPluginManager().disablePlugin(this);
            return;
        }

        Scheduler scheduler = new BukkitSchedulerAdapter(this);
        Messages messages = new Messages(config);
        SpawnManager spawn = new SpawnManager(getServer(), config, scheduler, getLogger());
        teleports = new TeleportManager(getServer(), config, messages, scheduler, getLogger());
        gui = new GuiManager(getServer(), config, messages, warps);
        warps.onChange(() -> {
            registerWarpPermissions();
            gui.refreshAll();
        });
        try {
            warps.load();
        } catch (Exception e) {
            // Spawn features keep working; warp edits are refused until the file is fixed.
            getLogger().log(Level.SEVERE, "warps.yml is invalid and was left untouched", e);
        }

        @SuppressWarnings("deprecation") // getDescription: the stable accessor for plugin.yml plugins
        String version = getDescription().getVersion();
        CommandHandler commands = new CommandHandler(config, messages, spawn, warps, teleports, gui,
                this::reload, version, getLogger(), GuiManager::isUsableIcon);
        gui.onSelect(commands::teleportToWarp);
        TabCompletion completion = new TabCompletion(warps, CritzWarpsPlugin::itemNames);
        for (String name : List.of("spawn", "setspawn", "warp", "warps", "setwarp", "delwarp", "critzwarps")) {
            PluginCommand command = getCommand(name);
            if (command == null) {
                throw new IllegalStateException("Command missing from plugin.yml: " + name);
            }
            command.setExecutor(commands);
            command.setTabCompleter(completion);
        }

        PluginManager plugins = getServer().getPluginManager();
        plugins.registerEvents(new PlayerListener(spawn, teleports), this);
        plugins.registerEvents(new GuiListener(gui, scheduler), this);
    }

    @Override
    public void onDisable() {
        if (teleports != null) {
            teleports.cancelAll(TeleportManager.Cancel.RELOAD);
        }
        if (gui != null) {
            gui.closeAll(); // open menus would become editable once listeners are gone
        }
        getServer().getScheduler().cancelTasks(this);
    }

    private void saveDefaults() {
        for (String file : List.of("config.yml", "warps.yml")) {
            if (!new java.io.File(getDataFolder(), file).exists()) {
                saveResource(file, false);
            }
        }
    }

    /** Returns null on success, otherwise a short description of what failed. */
    private String reload() {
        teleports.cancelAll(TeleportManager.Cancel.RELOAD);
        String file = "config.yml";
        try {
            config.reload();
            file = "warps.yml";
            warps.load();
            gui.reopenAll();
            return null;
        } catch (Exception e) {
            getLogger().log(Level.SEVERE, "Could not reload " + file, e);
            return file + " could not be read (see console)";
        }
    }

    private void registerWarpPermissions() {
        PluginManager plugins = getServer().getPluginManager();
        for (Warp warp : warps.all()) {
            if (plugins.getPermission(warp.permission()) == null) {
                plugins.addPermission(new Permission(warp.permission(),
                        "Use the " + warp.name() + " warp.", PermissionDefault.OP));
            }
        }
    }

    private static List<String> itemNames() {
        return Arrays.stream(Material.values())
                .filter(m -> !m.name().startsWith("LEGACY_") && m.isItem() && !m.isAir())
                .map(m -> m.name().toLowerCase(Locale.ROOT))
                .toList();
    }
}
