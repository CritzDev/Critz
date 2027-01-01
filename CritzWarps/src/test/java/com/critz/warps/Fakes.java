package com.critz.warps;

import com.critz.warps.config.ConfigManager;
import com.critz.warps.util.Scheduler;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;
import net.kyori.adventure.key.Key;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Server;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.util.BoundingBox;

/** Minimal stand-ins for server interfaces; unlisted methods return null, false or zero. */
public final class Fakes {
    private Fakes() {
    }

    public static <T> T fake(Class<T> type, Map<String, Function<Object[], Object>> methods) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (self, method, args) -> {
            Function<Object[], Object> handler = methods.get(method.getName());
            if (handler != null) {
                return handler.apply(args);
            }
            switch (method.getName()) {
                case "equals":
                    return self == args[0];
                case "hashCode":
                    return System.identityHashCode(self);
                case "toString":
                    return "fake " + type.getSimpleName();
                default:
            }
            Class<?> r = method.getReturnType();
            if (r == boolean.class) {
                return false;
            }
            if (r == int.class) {
                return 0;
            }
            if (r == double.class) {
                return 0d;
            }
            if (r == float.class) {
                return 0f;
            }
            if (r == long.class) {
                return 0L;
            }
            return null;
        }));
    }

    /** Ground is solid below y=64 and air above, unless lava is switched on. */
    public static final class FakeWorld {
        public boolean lava;
        public final World world;

        public FakeWorld() {
            WorldBorder border = fake(WorldBorder.class, Map.of("isInside", a -> true));
            world = fake(World.class, Map.of(
                    "getKey", a -> NamespacedKey.minecraft("overworld"),
                    "getMinHeight", a -> -64,
                    "getWorldBorder", a -> border,
                    "getChunkAtAsync", a -> CompletableFuture.completedFuture(null),
                    "getBlockAt", a -> block((int) a[1])));
        }

        private Block block(int y) {
            boolean solid = y < 64;
            Material type = lava ? Material.LAVA : solid ? Material.STONE : Material.AIR;
            return fake(Block.class, Map.of(
                    "getType", a -> type,
                    "isPassable", a -> !solid,
                    "getBoundingBox", a -> solid ? new BoundingBox(0, y, 0, 1, y + 1, 1) : new BoundingBox()));
        }
    }

    public static Server server(FakeWorld world, List<Player> online) {
        return fake(Server.class, Map.of(
                "getWorld", a -> world != null && (a[0] instanceof Key key
                        ? key.asString().equals("minecraft:overworld") : "world".equals(a[0])) ? world.world : null,
                "getOnlinePlayers", a -> online));
    }

    public static final class FakePlayer {
        public final UUID id = UUID.randomUUID();
        public final Set<String> permissions = new HashSet<>();
        public final List<String> messages = new ArrayList<>();
        public final List<Location> teleports = new ArrayList<>();
        public boolean playedBefore;
        public boolean online = true;
        public Location location;
        public final Player player;

        public FakePlayer(World world) {
            location = new Location(world, 0.5, 64, 0.5);
            player = fake(Player.class, Map.of(
                    "getUniqueId", a -> id,
                    "hasPlayedBefore", a -> playedBefore,
                    "isOnline", a -> online,
                    "getLocation", a -> location.clone(),
                    "hasPermission", a -> permissions.contains(a[0].toString()),
                    "sendMessage", a -> {
                        if (a[0] instanceof Component c) {
                            messages.add(PlainTextComponentSerializer.plainText().serialize(c));
                        }
                        return null;
                    },
                    "teleportAsync", a -> {
                        teleports.add((Location) a[0]);
                        return CompletableFuture.completedFuture(true);
                    }));
        }

        public boolean told(String fragment) {
            return messages.stream().anyMatch(m -> m.contains(fragment));
        }
    }

    public static final class FakeScheduler implements Scheduler {
        public final List<Runnable> repeating = new ArrayList<>();
        public final List<Runnable> delayed = new ArrayList<>();

        @Override
        public Runnable repeat(Runnable task, long period) {
            repeating.add(task);
            return () -> repeating.remove(task);
        }

        @Override
        public void later(Runnable task, long ticks) {
            delayed.add(task);
        }

        @Override
        public void main(Runnable task) {
            task.run();
        }

        public void second() {
            List.copyOf(repeating).forEach(Runnable::run);
        }

        public void runDelayed() {
            List<Runnable> due = List.copyOf(delayed);
            delayed.clear();
            due.forEach(Runnable::run);
        }
    }

    public static ConfigManager config(Path folder) throws Exception {
        ConfigManager config = new ConfigManager(folder,
                () -> Fakes.class.getClassLoader().getResourceAsStream("config.yml"));
        config.reload();
        return config;
    }
}
