package com.critz.warps.listener;

import com.critz.warps.spawn.SpawnManager;
import com.critz.warps.teleport.TeleportManager;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;

public final class PlayerListener implements Listener {
    private final SpawnManager spawn;
    private final TeleportManager teleports;

    public PlayerListener(SpawnManager spawn, TeleportManager teleports) {
        this.spawn = spawn;
        this.teleports = teleports;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        spawn.handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onRespawn(PlayerRespawnEvent event) {
        spawn.handleRespawn(event);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(PlayerMoveEvent event) {
        teleports.handleMove(event.getPlayer(), event.getTo());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player player && event.getDamage() > 0) {
            teleports.handleDamage(player);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDeath(PlayerDeathEvent event) {
        teleports.cancel(event.getEntity().getUniqueId(), TeleportManager.Cancel.DEATH);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        teleports.cancel(event.getPlayer().getUniqueId(), TeleportManager.Cancel.QUIT);
    }
}
