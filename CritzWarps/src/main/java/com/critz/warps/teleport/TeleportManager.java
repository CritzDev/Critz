package com.critz.warps.teleport;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.config.LocationData;
import com.critz.warps.config.Messages;
import com.critz.warps.util.Scheduler;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.entity.Player;

/** Runs delayed teleports. At most one per player; all methods are main-thread only. */
public final class TeleportManager {
    public enum Cancel { MOVE, DAMAGE, DEATH, RELOAD, QUIT }

    private static final class Pending {
        private final Player player;
        private final LocationData target;
        private final Component destination;
        private final BooleanSupplier stillAllowed;
        private final Location start;
        private Runnable task = () -> {
        };
        private int remaining;
        private boolean teleporting;

        private Pending(Player player, LocationData target, Component destination, BooleanSupplier stillAllowed) {
            this.player = player;
            this.target = target;
            this.destination = destination;
            this.stillAllowed = stillAllowed;
            this.start = player.getLocation().clone();
        }
    }

    private final Server server;
    private final ConfigManager config;
    private final Messages messages;
    private final Scheduler scheduler;
    private final Logger logger;
    private final Map<UUID, Pending> pending = new HashMap<>();

    public TeleportManager(Server server, ConfigManager config, Messages messages, Scheduler scheduler, Logger logger) {
        this.server = server;
        this.config = config;
        this.messages = messages;
        this.scheduler = scheduler;
        this.logger = logger;
    }

    public boolean isPending(UUID id) {
        return pending.containsKey(id);
    }

    public void request(Player player, LocationData target, Component destination, BooleanSupplier stillAllowed) {
        if (isPending(player.getUniqueId())) {
            messages.send(player, "already-teleporting");
            return;
        }
        if (target.resolve(server) == null) {
            messages.send(player, "world-unavailable");
            return;
        }
        Pending entry = new Pending(player, target, destination, stillAllowed);
        entry.remaining = Math.clamp(config.get().getInt("teleport.delay-seconds"), 0, 3600);
        pending.put(player.getUniqueId(), entry);
        if (entry.remaining == 0) {
            execute(entry);
            return;
        }
        announce(entry);
        entry.task = scheduler.repeat(() -> tick(entry), 20L);
    }

    private void tick(Pending entry) {
        if (pending.get(entry.player.getUniqueId()) != entry || entry.teleporting) {
            entry.task.run();
            return;
        }
        if (!entry.player.isOnline()) {
            cancel(entry.player.getUniqueId(), Cancel.QUIT);
            return;
        }
        // Covers vehicles and teleports by other plugins, which fire no move event.
        handleMove(entry.player, entry.player.getLocation());
        if (pending.get(entry.player.getUniqueId()) != entry) {
            return;
        }
        if (--entry.remaining > 0) {
            if (config.get().getBoolean("teleport.countdown")) {
                announce(entry);
            }
            return;
        }
        entry.task.run();
        execute(entry);
    }

    private void announce(Pending entry) {
        String key = config.get().getBoolean("teleport.cancel-on-move") ? "countdown" : "countdown-start";
        messages.send(entry.player, key, Placeholder.component("destination", entry.destination),
                Placeholder.unparsed("seconds", Integer.toString(entry.remaining)));
        messages.play(entry.player, "countdown");
    }

    private void execute(Pending entry) {
        Location location = entry.target.resolve(server);
        if (location == null) {
            fail(entry, "world-unavailable");
            return;
        }
        location.getWorld().getChunkAtAsync(location.getBlockX() >> 4, location.getBlockZ() >> 4)
                .whenComplete((chunk, error) -> scheduler.main(() -> arrive(entry, error)));
    }

    private void arrive(Pending entry, Throwable error) {
        Player player = entry.player;
        if (pending.get(player.getUniqueId()) != entry) {
            return; // cancelled while the chunk was loading
        }
        Location location = entry.target.resolve(server);
        if (!player.isOnline() || player.isDead()) {
            pending.remove(player.getUniqueId());
        } else if (error != null) {
            logger.log(Level.WARNING, "Could not load destination chunk", error);
            fail(entry, "teleport-failed");
        } else if (location == null) {
            fail(entry, "world-unavailable");
        } else if (!entry.stillAllowed.getAsBoolean()) {
            fail(entry, "no-permission");
        } else {
            if (config.get().getBoolean("safety.enabled")) {
                List<String> hazards = config.get().getStringList("safety.hazards");
                location = SafetyChecker.find(location, config.get().getInt("safety.search-up"),
                        new HashSet<>(hazards));
            }
            if (location == null) {
                fail(entry, "unsafe");
                return;
            }
            entry.teleporting = true;
            player.teleportAsync(location).whenComplete((success, failure) -> scheduler.main(() -> {
                pending.remove(player.getUniqueId(), entry);
                if (failure != null || !Boolean.TRUE.equals(success)) {
                    messages.send(player, "teleport-failed");
                } else {
                    player.setFallDistance(0f);
                    messages.send(player, "teleported", Placeholder.component("destination", entry.destination));
                    messages.play(player, "success");
                }
            }));
        }
    }

    private void fail(Pending entry, String key) {
        pending.remove(entry.player.getUniqueId(), entry);
        messages.send(entry.player, key);
        messages.play(entry.player, "cancelled");
    }

    public void handleMove(Player player, Location to) {
        Pending entry = pending.get(player.getUniqueId());
        if (entry == null || entry.teleporting || !config.get().getBoolean("teleport.cancel-on-move")) {
            return;
        }
        double tolerance = Math.max(0, config.get().getDouble("teleport.move-tolerance"));
        if (entry.start.getWorld() != to.getWorld() || entry.start.distanceSquared(to) > tolerance * tolerance) {
            cancel(player.getUniqueId(), Cancel.MOVE);
        }
    }

    public void handleDamage(Player player) {
        if (config.get().getBoolean("teleport.cancel-on-damage")) {
            cancel(player.getUniqueId(), Cancel.DAMAGE);
        }
    }

    public void cancel(UUID id, Cancel reason) {
        Pending entry = pending.get(id);
        if (entry == null || entry.teleporting) {
            return;
        }
        pending.remove(id);
        entry.task.run();
        if (reason != Cancel.QUIT) {
            messages.send(entry.player, "cancelled-" + reason.name().toLowerCase(java.util.Locale.ROOT));
            messages.play(entry.player, "cancelled");
        }
    }

    public void cancelAll(Cancel reason) {
        List.copyOf(pending.keySet()).forEach(id -> cancel(id, reason));
    }
}
