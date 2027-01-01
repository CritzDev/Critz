package com.critz.warps.spawn;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.LocationData;
import com.critz.warps.util.Scheduler;
import java.io.IOException;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class SpawnManager {
    private final Server server;
    private final ConfigManager config;
    private final Scheduler scheduler;
    private final Logger logger;

    public SpawnManager(Server server, ConfigManager config, Scheduler scheduler, Logger logger) {
        this.server = server;
        this.config = config;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    public LocationData spawn() {
        return config.spawn();
    }

    public void setSpawn(Location location) throws IOException, InvalidConfigurationException {
        config.saveSpawn(LocationData.of(location));
    }

    public void handleJoin(Player player) {
        if (player.hasPlayedBefore() || !config.get().getBoolean("spawn.first-join-teleport")) {
            return;
        }
        // One tick later the client has finished joining.
        scheduler.later(() -> {
            Location target = target();
            if (target != null && player.isOnline()) {
                player.teleportAsync(target);
            }
        }, 1L);
    }

    public void handleRespawn(PlayerRespawnEvent event) {
        if (event.getRespawnReason() != PlayerRespawnEvent.RespawnReason.DEATH
                || !config.get().getBoolean("spawn.death-respawn")) {
            return;
        }
        if ((event.isBedSpawn() || event.isAnchorSpawn())
                && !config.get().getBoolean("spawn.override-bed-and-anchor")) {
            return;
        }
        Location target = target();
        if (target != null) {
            event.setRespawnLocation(target);
        }
    }

    private Location target() {
        LocationData spawn = spawn();
        if (spawn == null) {
            return null;
        }
        Location location = spawn.resolve(server);
        if (location == null) {
            logger.warning("Spawn world '" + spawn.world() + "' is not loaded");
        }
        return location;
    }
}
