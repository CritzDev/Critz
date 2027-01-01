package com.critz.warps.config;

import net.kyori.adventure.key.Key;
import org.bukkit.Location;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;

/** A stored position. The world is kept by key so it can be resolved (or found missing) later. */
public record LocationData(String world, double x, double y, double z, float yaw, float pitch) {

    public static LocationData of(Location location) {
        World world = location.getWorld();
        if (world == null) {
            throw new IllegalArgumentException("Location has no world");
        }
        return new LocationData(world.getKey().asString(), location.getX(), location.getY(), location.getZ(),
                location.getYaw(), location.getPitch());
    }

    /** Returns null when the section is missing or incomplete. */
    public static LocationData read(ConfigurationSection section) {
        if (section == null) {
            return null;
        }
        String world = section.getString("world", "");
        if (world.isBlank() || !(section.get("x") instanceof Number x) || !(section.get("y") instanceof Number y)
                || !(section.get("z") instanceof Number z)) {
            return null;
        }
        if (!Double.isFinite(x.doubleValue()) || !Double.isFinite(y.doubleValue()) || !Double.isFinite(z.doubleValue())) {
            return null;
        }
        return new LocationData(world, x.doubleValue(), y.doubleValue(), z.doubleValue(),
                (float) section.getDouble("yaw"), (float) section.getDouble("pitch"));
    }

    public void write(ConfigurationSection section) {
        section.set("world", world);
        section.set("x", x);
        section.set("y", y);
        section.set("z", z);
        section.set("yaw", yaw);
        section.set("pitch", pitch);
    }

    /** Returns null when the world is not loaded. Accepts a world key or a legacy world name. */
    public Location resolve(Server server) {
        World target = null;
        if (world.indexOf(':') >= 0) {
            if (Key.parseable(world)) {
                target = server.getWorld(Key.key(world));
            }
        } else {
            target = server.getWorld(world);
        }
        return target == null ? null : new Location(target, x, y, z, yaw, pitch);
    }
}
