package com.critz.warps.util;

/** Main-thread scheduling, abstracted so teleport logic can be tested without a server. */
public interface Scheduler {
    /** Runs the task every {@code period} ticks, first after one period. Returns a cancel handle. */
    Runnable repeat(Runnable task, long period);

    void later(Runnable task, long ticks);

    /** Runs immediately if already on the main thread, otherwise on the next tick. */
    void main(Runnable task);
}
