package com.critz.warps;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.spawn.SpawnManager;
import java.nio.file.Path;
import java.util.List;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SpawnManagerTest {
    @TempDir
    Path folder;
    private final Fakes.FakeWorld world = new Fakes.FakeWorld();
    private final Fakes.FakeScheduler scheduler = new Fakes.FakeScheduler();
    private ConfigManager config;
    private SpawnManager spawn;
    private Fakes.FakePlayer player;

    @BeforeEach
    void setUp() throws Exception {
        config = Fakes.config(folder);
        spawn = new SpawnManager(Fakes.server(world, List.of()), config, scheduler, Logger.getLogger("test"));
        spawn.setSpawn(new Location(world.world, 10.5, 64, -3.5, 90f, 10f));
        player = new Fakes.FakePlayer(world.world);
    }

    @Test
    void firstJoinTeleportsToSpawn() {
        spawn.handleJoin(player.player);
        scheduler.runDelayed();
        assertEquals(1, player.teleports.size());
        assertEquals(10.5, player.teleports.get(0).getX());
    }

    @Test
    void returningPlayerStaysPut() {
        player.playedBefore = true;
        spawn.handleJoin(player.player);
        scheduler.runDelayed();
        assertTrue(player.teleports.isEmpty());
    }

    @Test
    void firstJoinCanBeDisabled() {
        config.get().set("spawn.first-join-teleport", false);
        spawn.handleJoin(player.player);
        scheduler.runDelayed();
        assertTrue(player.teleports.isEmpty());
    }

    private PlayerRespawnEvent respawn(boolean bed, boolean anchor, PlayerRespawnEvent.RespawnReason reason) {
        PlayerRespawnEvent event = new PlayerRespawnEvent(player.player,
                new Location(world.world, 500, 70, 500), bed, anchor, false, reason);
        spawn.handleRespawn(event);
        return event;
    }

    @Test
    void deathRespawnUsesSpawn() {
        assertEquals(10.5, respawn(false, false, PlayerRespawnEvent.RespawnReason.DEATH).getRespawnLocation().getX());
    }

    @Test
    void bedAndAnchorAreOverridden() {
        assertEquals(10.5, respawn(true, false, PlayerRespawnEvent.RespawnReason.DEATH).getRespawnLocation().getX());
        assertEquals(10.5, respawn(false, true, PlayerRespawnEvent.RespawnReason.DEATH).getRespawnLocation().getX());
    }

    @Test
    void overrideCanBeDisabled() {
        config.get().set("spawn.override-bed-and-anchor", false);
        assertEquals(500, respawn(true, false, PlayerRespawnEvent.RespawnReason.DEATH).getRespawnLocation().getX());
        assertEquals(500, respawn(false, true, PlayerRespawnEvent.RespawnReason.DEATH).getRespawnLocation().getX());
    }

    @Test
    void endPortalReturnIsNotChanged() {
        assertEquals(500,
                respawn(false, false, PlayerRespawnEvent.RespawnReason.END_PORTAL).getRespawnLocation().getX());
    }

    @Test
    void spawnSurvivesRestart() throws Exception {
        ConfigManager restarted = Fakes.config(folder);
        assertEquals("minecraft:overworld", restarted.spawn().world());
        assertEquals(-3.5, restarted.spawn().z());
        assertEquals(90f, restarted.spawn().yaw());
        assertEquals(10f, restarted.spawn().pitch());
    }
}
