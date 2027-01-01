package com.critz.warps.util;

import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

public final class BukkitSchedulerAdapter implements Scheduler {
    private final Plugin plugin;

    public BukkitSchedulerAdapter(Plugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public Runnable repeat(Runnable task, long period) {
        BukkitTask handle = plugin.getServer().getScheduler().runTaskTimer(plugin, task, period, period);
        return handle::cancel;
    }

    @Override
    public void later(Runnable task, long ticks) {
        plugin.getServer().getScheduler().runTaskLater(plugin, task, ticks);
    }

    @Override
    public void main(Runnable task) {
        if (plugin.getServer().isPrimaryThread()) {
            task.run();
        } else if (plugin.isEnabled()) {
            plugin.getServer().getScheduler().runTask(plugin, task);
        }
    }
}
