package com.critz.warps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.critz.warps.config.LocationData;
import com.critz.warps.warp.Warp;
import com.critz.warps.warp.WarpManager;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.configuration.InvalidConfigurationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class WarpManagerTest {
    @TempDir
    Path folder;

    private WarpManager load() throws Exception {
        WarpManager manager = new WarpManager(folder, Logger.getLogger("test"));
        manager.load();
        return manager;
    }

    private static Warp warp(String name, boolean restricted) {
        return new Warp(name, "<gold>Market", "Trade here", "EMERALD", restricted,
                new LocationData("minecraft:overworld", 1.5, 64, 2.5, 45f, 5f));
    }

    @Test
    void createPersistAndDelete() throws Exception {
        WarpManager manager = load();
        manager.put(warp("market", true));
        assertEquals(warp("market", true), load().get("MARKET"));
        assertTrue(manager.delete("Market"));
        assertFalse(manager.delete("market"));
        assertNull(load().get("market"));
    }

    @Test
    void namesAreValidated() {
        assertTrue(WarpManager.isValidName("pvp_arena-2"));
        assertFalse(WarpManager.isValidName("list"));
        assertFalse(WarpManager.isValidName("a.b"));
        assertFalse(WarpManager.isValidName(""));
    }

    @Test
    void brokenFileIsNeverOverwritten() throws Exception {
        Path file = folder.resolve("warps.yml");
        Files.writeString(file, "warps: [unclosed");
        WarpManager manager = new WarpManager(folder, Logger.getLogger("test"));
        assertThrows(InvalidConfigurationException.class, manager::load);
        assertThrows(IOException.class, () -> manager.put(warp("market", false)));
        assertEquals("warps: [unclosed", Files.readString(file));
    }

    @Test
    void invalidEntriesAreSkippedButKept() throws Exception {
        Files.writeString(folder.resolve("warps.yml"), "warps:\n  broken:\n    icon: STONE\n");
        WarpManager manager = load();
        assertNull(manager.get("broken"));
        manager.put(warp("market", false));
        assertTrue(Files.readString(folder.resolve("warps.yml")).contains("broken"));
    }

    @Test
    void perWarpPermissions() {
        Fakes.FakePlayer player = new Fakes.FakePlayer(null);
        assertTrue(WarpManager.canAccess(player.player, warp("open", false)));
        assertFalse(WarpManager.canAccess(player.player, warp("vip", true)));
        player.permissions.add("critzwarps.warp.vip");
        assertTrue(WarpManager.canAccess(player.player, warp("vip", true)));
        player.permissions.clear();
        player.permissions.add("critzwarps.admin");
        assertNotNull(player.player);
        assertTrue(WarpManager.canAccess(player.player, warp("vip", true)));
    }
}
