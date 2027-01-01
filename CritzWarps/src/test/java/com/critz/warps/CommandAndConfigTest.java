package com.critz.warps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.critz.warps.command.CommandHandler;
import com.critz.warps.command.TabCompletion;
import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.LocationData;
import com.critz.warps.config.Messages;
import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CommandAndConfigTest {
    @TempDir
    Path folder;

    private static Command command(String name) {
        return new Command(name) {
            @Override
            public boolean execute(CommandSender sender, String label, String[] args) {
                return true;
            }
        };
    }

    @Test
    void reloadAppliesChangesAndSurvivesBadYaml() throws Exception {
        ConfigManager config = Fakes.config(folder);
        Path file = folder.resolve("config.yml");
        Files.writeString(file, "teleport:\n  delay-seconds: 9\n");
        config.reload();
        assertEquals(9, config.get().getInt("teleport.delay-seconds"));
        assertEquals("CritzWarps", config.get().getString("gui.title"), "defaults fill missing keys");
        Files.writeString(file, "teleport: [broken");
        assertThrows(InvalidConfigurationException.class, config::reload);
        assertEquals(9, config.get().getInt("teleport.delay-seconds"));
    }

    @Test
    void adminCommandsNeedPermission() throws Exception {
        ConfigManager config = Fakes.config(folder);
        WarpManager warps = new WarpManager(folder, Logger.getLogger("test"));
        warps.load();
        CommandHandler handler = new CommandHandler(config, new Messages(config), null, warps, null, null,
                () -> {
                    throw new AssertionError("reload must not run");
                }, "1.0.0", Logger.getLogger("test"), name -> true);
        Fakes.FakePlayer player = new Fakes.FakePlayer(null);
        for (String name : List.of("setspawn", "setwarp", "delwarp", "critzwarps")) {
            player.messages.clear();
            handler.onCommand(player.player, command(name), name, new String[]{"reload"});
            assertTrue(player.told("do not have permission"), name);
        }
        for (String name : List.of("warps", "warp")) {
            player.messages.clear();
            handler.onCommand(player.player, command(name), name, new String[]{"list"});
            assertTrue(player.told("do not have permission"), name);
        }
    }

    @Test
    void tabCompletionHidesLockedWarpsAndAdminCommands() throws Exception {
        WarpManager warps = new WarpManager(folder, Logger.getLogger("test"));
        warps.load();
        LocationData here = new LocationData("minecraft:overworld", 0, 64, 0, 0, 0);
        warps.put(new Warp("market", "Market", "", "STONE", false, here));
        warps.put(new Warp("vip", "VIP", "", "STONE", true, here));
        TabCompletion completion = new TabCompletion(warps, () -> List.of("stone"));
        Fakes.FakePlayer player = new Fakes.FakePlayer(null);
        player.permissions.add("critzwarps.warp");
        assertEquals(List.of("market"),
                completion.onTabComplete(player.player, command("warp"), "warp", new String[]{""}));
        assertEquals(List.of(),
                completion.onTabComplete(player.player, command("critzwarps"), "cw", new String[]{""}));
        player.permissions.add("critzwarps.admin");
        assertEquals(List.of("vip"),
                completion.onTabComplete(player.player, command("critzwarps"), "cw", new String[]{"seticon", "v"}));
    }
}
