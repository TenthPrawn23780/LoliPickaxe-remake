package com.anotherstar.lolipickaxe.combat;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 范围攻击分帧批量秒杀：把大量目标摊到多个 tick 处理，避免一次范围攻击造成单 tick 卡死。
 *
 * <p>每 tick 最多处理 96 个目标、最多耗时 4000 微秒；任务 200 tick 后过期。</p>
 */
public final class LoliAreaKillScheduler {

    private LoliAreaKillScheduler() {}

    private static final int MAX_PER_TICK = 96;
    private static final long MAX_MICROS_PER_TICK = 4000L;
    private static final int MAX_QUEUE = 8192;
    private static final long TTL_TICKS = 200L;

    private static final class Task {
        final Runnable action;
        final long expire;
        Task(Runnable action, long expire) {
            this.action = action;
            this.expire = expire;
        }
    }

    private static final Queue<Task> QUEUE = new ConcurrentLinkedQueue<Task>();

    public static void submit(Runnable action, long gameTime) {
        if (action == null) return;
        if (QUEUE.size() >= MAX_QUEUE) return;
        QUEUE.add(new Task(action, gameTime + TTL_TICKS));
    }

    public static void tick(long gameTime) {
        long start = System.nanoTime();
        int done = 0;
        while (!QUEUE.isEmpty() && done < MAX_PER_TICK) {
            if ((System.nanoTime() - start) / 1000L > MAX_MICROS_PER_TICK) break;
            Task t = QUEUE.poll();
            if (t == null) break;
            if (gameTime > t.expire) continue;
            try {
                t.action.run();
            } catch (Throwable ignored) {
            }
            done++;
        }
    }

    public static int pending() {
        return QUEUE.size();
    }

    public static void prune() {
        if (QUEUE.size() > MAX_QUEUE) QUEUE.clear();
    }
}
