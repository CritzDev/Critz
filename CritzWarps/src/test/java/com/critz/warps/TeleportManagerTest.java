package com.critz.warps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.LocationData;
import com.critz.warps.config.Messages;
import com.critz.warps.teleport.TeleportManager;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TeleportManagerTest {
    @TempDir
    Path folder;
    private final Fakes.FakeWorld world = new Fakes.FakeWorld();
    private final Fakes.FakeScheduler scheduler = new Fakes.FakeScheduler();
    private final LocationData target = new LocationData("minecraft:overworld", 20.5, 64, 20.5, 0, 0);
    private ConfigManager config;
    private TeleportManager teleports;
    private Fakes.FakePlayer player;

    @BeforeEach
    void setUp() throws Exception {
        config = Fakes.config(folder);
        teleports = new TeleportManager(Fakes.server(world, List.of()), config, new Messages(config), scheduler,
                Logger.getLogger("test"));
        player = new Fakes.FakePlayer(world.world);
    }

    private void request() {
        teleports.request(player.player, target, Component.text("market"), () -> true);
    }

    private void finish() {
        for (int i = 0; i < 3; i++) {
            scheduler.second();
        }
    }

    @Test
    void teleportsAfterDelay() {
        request();
        scheduler.second();
        scheduler.second();
        assertTrue(player.teleports.isEmpty());
        scheduler.second();
        assertEquals(1, player.teleports.size());
        assertTrue(scheduler.repeating.isEmpty());
        assertFalse(teleports.isPending(player.id));
    }

    @Test
    void movementCancels() {
        request();
        teleports.handleMove(player.player, player.location.clone().add(1, 0, 0));
        finish();
        assertTrue(player.teleports.isEmpty());
        assertTrue(player.told("because you moved"));
        assertTrue(scheduler.repeating.isEmpty());
    }

    @Test
    void lookingAroundDoesNotCancel() {
        request();
        teleports.handleMove(player.player, player.location.clone().setRotation(180, 30));
        assertTrue(teleports.isPending(player.id));
    }

    @Test
    void damageCancels() {
        request();
        teleports.handleDamage(player.player);
        finish();
        assertTrue(player.teleports.isEmpty());
        assertTrue(player.told("took damage"));
    }

    @Test
    void duplicateRequestsAreRejected() {
        request();
        request();
        assertEquals(1, scheduler.repeating.size());
        assertTrue(player.told("already have a teleport"));
    }

    @Test
    void offlinePlayerIsDropped() {
        request();
        player.online = false;
        finish();
        assertTrue(player.teleports.isEmpty());
        assertFalse(teleports.isPending(player.id));
    }

    @Test
    void unloadedWorldIsRefused() {
        teleports.request(player.player, new LocationData("minecraft:missing", 0, 64, 0, 0, 0),
                Component.text("x"), () -> true);
        assertTrue(player.told("not loaded"));
        assertFalse(teleports.isPending(player.id));
    }

    @Test
    void unsafeDestinationIsRefused() {
        world.lava = true;
        request();
        finish();
        assertTrue(player.teleports.isEmpty());
        assertTrue(player.told("not safe"));
    }

    @Test
    void buriedTargetMovesUp() {
        config.get().set("teleport.delay-seconds", 0);
        teleports.request(player.player, new LocationData("minecraft:overworld", 1, 62, 1, 0, 0),
                Component.text("x"), () -> true);
        assertEquals(64, player.teleports.get(0).getY());
    }

    @Test
    void permissionIsRecheckedOnArrival() {
        config.get().set("teleport.delay-seconds", 0);
        teleports.request(player.player, target, Component.text("x"), () -> false);
        assertTrue(player.teleports.isEmpty());
    }
}
