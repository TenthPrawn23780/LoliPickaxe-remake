package com.anotherstar.lolipickaxe.combat;

import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.ThreadLocalRandom;

/**
 * 延迟反应：检测到篡改后延迟随机时间再响应（5000~120000ms），降低被探测风险。
 */
public final class LoliReaction {

    private LoliReaction() {}

    private static final class Action {
        final int site;
        final int tier;
        final long dueAt;
        Action(int site, int tier, long dueAt) {
            this.site = site;
            this.tier = tier;
            this.dueAt = dueAt;
        }
    }

    private static final Queue<Action> QUEUE = new ConcurrentLinkedQueue<Action>();
    private static volatile boolean unstable;
    private static volatile long verifyInterval = 1000L;

    public static void schedule(int site, int tier) {
        long delay = 5000L + ThreadLocalRandom.current().nextLong(115000L);
        if (QUEUE.size() > 512) QUEUE.clear();
        QUEUE.add(new Action(site, tier, System.currentTimeMillis() + delay));
    }

    public static void tick() {
        long now = System.currentTimeMillis();
        Action a;
        while ((a = QUEUE.peek()) != null && a.dueAt <= now) {
            QUEUE.poll();
            react(a);
        }
    }

    private static void react(Action a) {
        unstable = true;
        verifyInterval = Math.max(200L, verifyInterval / 2);
        try {
            LoliIntegrity.repair();
        } catch (Throwable ignored) {
        }
    }

    public static boolean unstable() {
        return unstable;
    }

    public static long verifyInterval() {
        return verifyInterval;
    }

    public static void reset() {
        unstable = false;
        verifyInterval = 1000L;
    }

    public static void prune() {
        if (QUEUE.size() > 512) QUEUE.clear();
    }
}
