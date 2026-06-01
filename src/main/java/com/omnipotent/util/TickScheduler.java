package com.omnipotent.util;

import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.time.Duration;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side tick scheduler. Tasks fire every {@code interval} ticks and are
 * removed automatically once they return {@code true}.
 *
 * Port of the 1.12.2 TickScheduler, simplified for 1.20.1.
 */
public class TickScheduler {

    private static final Map<Integer, TickTask> tasks = new ConcurrentHashMap<>();
    private static final Queue<Integer> toRemove = new LinkedList<>();
    private static final Random RAND = new Random();

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        for (var entry : tasks.entrySet()) {
            entry.getValue().tick();
            if (entry.getValue().isDone()) toRemove.add(entry.getKey());
        }
        while (!toRemove.isEmpty()) tasks.remove(toRemove.poll());
    }

    /**
     * Schedule a repeating task. The callable fires every {@code interval} and
     * is removed when it returns {@code true}. Returns a cancellation token.
     */
    public static int schedule(Duration interval, Callable<Boolean> task) {
        int id;
        do { id = RAND.nextInt(); } while (tasks.containsKey(id));
        tasks.put(id, new TickTask(toTicks(interval), task));
        return id;
    }

    public static void cancel(int id) {
        tasks.remove(id);
    }

    private static int toTicks(Duration d) {
        long ms = d.toMillis();
        if (ms < 50) throw new IllegalArgumentException("Duration must be >= 1 tick (50 ms)");
        return (int) Math.round(ms / 50.0);
    }

    private static class TickTask {
        private final int interval;
        private final Callable<Boolean> task;
        private int elapsed = 0;
        private boolean done = false;

        TickTask(int interval, Callable<Boolean> task) {
            this.interval = interval;
            this.task = task;
        }

        void tick() {
            if (done) return;
            if (++elapsed >= interval) {
                elapsed = 0;
                try {
                    if (Boolean.TRUE.equals(task.call())) done = true;
                } catch (Exception e) {
                    done = true;
                }
            }
        }

        boolean isDone() { return done; }
    }
}
