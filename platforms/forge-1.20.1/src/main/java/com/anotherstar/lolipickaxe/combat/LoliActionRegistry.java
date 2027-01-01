package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 动作去重。
 *
 * <p>同一次玩家动作会经过多个入口（近战回调、伤害事件、范围攻击、持续任务），
 * 如果每个入口都独立结算，就会出现重复掉落、重复死亡、互相抵消。
 * 这里给每个动作一个唯一编号，同一编号对同一目标、同一生命代次只允许结算一次。</p>
 */
public final class LoliActionRegistry {

    private LoliActionRegistry() {}

    private static final AtomicLong ACTION_COUNTER = new AtomicLong();
    /** 已结算动作：actionId+target+epoch -> 过期时间。 */
    private static final Map<String, Long> DONE = new ConcurrentHashMap<String, Long>();
    /** 保留时长：足够覆盖同一 tick 内的所有回调。 */
    private static final long KEEP_TICKS = 40L;

    /** 生成一个新的动作编号。 */
    public static long nextActionId() {
        return ACTION_COUNTER.incrementAndGet();
    }

    /** 动作键：动作编号 + 目标 + 生命代次。 */
    public static String key(long actionId, UUID target, long epoch) {
        return actionId + "|" + target + "|" + epoch;
    }

    /**
     * 尝试占位本次结算。
     *
     * @return true 表示这是首次结算，应当继续；false 表示同一动作已结算过，必须跳过。
     */
    public static boolean begin(String key, long gameTime) {
        Long expire = DONE.get(key);
        if (expire != null) {
            if (gameTime <= expire) return false;
            DONE.remove(key);
        }
        DONE.put(key, gameTime + KEEP_TICKS);
        return true;
    }

    /** 释放占位（结算失败时允许重试）。 */
    public static void abort(String key) {
        DONE.remove(key);
    }

    /** 清理过期记录。 */
    public static void prune(long gameTime) {
        if (DONE.isEmpty()) return;
        DONE.entrySet().removeIf(entry -> entry.getValue() < gameTime);
    }
}
