package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * 分帧调度：把后续清除任务摊到多个 tick，避免一次清除大量实体卡住主线程。
 *
 * <p>默认每 tick 最多 64 个、最多耗时 2500 微秒。</p>
 */
public final class LoliPurgeScheduler {

    private LoliPurgeScheduler() {}

    private static final int MAX_PER_TICK = 64;
    private static final long MAX_MICROS_PER_TICK = 2500L;
    private static final int MAX_QUEUE = 4096;
    private static final long EXPIRE_TICKS = 40L;

    private static final class Task {
        final Object entity;
        final long expire;
        Task(Object entity, long expire) {
            this.entity = entity;
            this.expire = expire;
        }
    }

    private static final Queue<Task> QUEUE = new ConcurrentLinkedQueue<Task>();

    /** 提交一个后续清除任务。 */
    public static void submit(Object entity, long gameTime) {
        if (entity == null) return;
        if (QUEUE.size() > MAX_QUEUE) QUEUE.clear();
        QUEUE.add(new Task(entity, gameTime + EXPIRE_TICKS));
    }

    /** 每 tick 推进。 */
    public static void tick(long gameTime) {
        long start = System.nanoTime();
        int done = 0;
        while (!QUEUE.isEmpty() && done < MAX_PER_TICK) {
            long elapsedMicros = (System.nanoTime() - start) / 1000L;
            if (elapsedMicros > MAX_MICROS_PER_TICK) break;
            Task t = QUEUE.poll();
            if (t == null) break;
            if (gameTime > t.expire) continue;
            Object entity = t.entity;
            if (entity == null) continue;
            try {
                Object level = invokeNoArg(entity, "level");
                if (level == null) level = invokeNoArg(entity, "getLevel");
                if (level == null) level = invokeNoArg(entity, "world");
                if (level != null) LoliFullPurge.purge(level, entity);
            } catch (Throwable ignored) {
            }
            done++;
        }
    }

    public static void prune() {
        if (QUEUE.size() > MAX_QUEUE) QUEUE.clear();
    }

    private static Object invokeNoArg(Object obj, String name) {
        if (obj == null) return null;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0) {
                    m.setAccessible(true);
                    return m.invoke(obj);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
