package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 统一调试日志：把本模组的关键活动（以及其它模组对实体的异常写入/移除/伤害尝试）
 * 写到游戏日志里，便于定位对方拦截行为。完全版本之前不删除。
 */
public final class LoliLog {

    private LoliLog() {}

    private static final Map<String, Long> THROTTLE = new ConcurrentHashMap<String, Long>();
    private static final long DEFAULT_INTERVAL = 500L;

    public static void log(String key, String message) {
        log(key, message, DEFAULT_INTERVAL);
    }

    public static void log(String key, String message, long intervalMs) {
        try {
            long now = System.currentTimeMillis();
            if (intervalMs > 0L) {
                Long last = THROTTLE.get(key);
                if (last != null && now - last < intervalMs) return;
            }
            if (THROTTLE.size() > 4096) THROTTLE.clear();
            THROTTLE.put(key, now);
            System.out.println("[LoliPickaxe][" + key + "] " + message);
        } catch (Throwable ignored) {
        }
    }

    /** 一次性事件（不去重）。 */
    public static void info(String key, String message) {
        log(key, message, 0L);
    }
}
