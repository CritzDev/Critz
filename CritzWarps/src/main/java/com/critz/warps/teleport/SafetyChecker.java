package com.critz.warps.teleport;

import java.util.Set;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;

/** Finds a position at or just above the target where a standing player is not harmed. */
public final class SafetyChecker {
    private static final double HEIGHT = 1.8;
    private static final double EPSILON = 0.001;

    private SafetyChecker() {
    }

    /** The target chunk must already be loaded. Returns null if nothing safe is found. */
    public static Location find(Location target, int searchUp, Set<String> hazards) {
        for (int offset = 0; offset <= Math.max(0, searchUp); offset++) {
            Location candidate = target.clone().add(0, offset, 0);
            if (offset > 0) {
                candidate.setY(Math.floor(candidate.getY()));
            }
            if (isSafe(candidate, hazards)) {
                return candidate;
            }
        }
        return null;
    }

    static boolean isSafe(Location location, Set<String> hazards) {
        World world = location.getWorld();
        double y = location.getY();
        int x = location.getBlockX();
        int z = location.getBlockZ();
        if (world == null || y <= world.getMinHeight() || !world.getWorldBorder().isInside(location)) {
            return false;
        }
        boolean supported = false;
        for (int by = (int) Math.floor(y); by <= (int) Math.floor(y + HEIGHT); by++) {
            Block block = world.getBlockAt(x, by, z);
            if (hazards.contains(block.getType().name())) {
                return false;
            }
            if (block.isPassable()) {
                continue;
            }
            if (block.getBoundingBox().getMaxY() <= y + EPSILON) {
                supported = true; // standing on a slab, path or similar
            } else if (block.getBoundingBox().getMinY() < y + HEIGHT - EPSILON) {
                return false;
            }
        }
        Block below = world.getBlockAt(x, (int) Math.floor(y) - 1, z);
        if (hazards.contains(below.getType().name())) {
            return false;
        }
        return supported || !below.isPassable() || below.isLiquid();
    }
}
