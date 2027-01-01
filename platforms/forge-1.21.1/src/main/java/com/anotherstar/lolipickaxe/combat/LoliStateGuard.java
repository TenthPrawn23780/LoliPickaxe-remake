package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 白名单式状态防御。
 *
 * <p>不问「这个伤害是否来自敌人」，而问「这次状态变化是否合法」。
 * 本模组自己的写入、玩家主动操作、原版系统产生的变化都记为「已解释」；
 * 其它来源的写入默认不解释，因此会被拒绝或按最小修复原则恢复。</p>
 *
 * <p>只依赖通用技术条件（写入来源、时间、字段），不识别任何模组身份。</p>
 */
public final class LoliStateGuard {

    private LoliStateGuard() {}

    /** 状态变化来源。 */
    public enum Source {
        /** 本模组自己写入（合法）。 */
        SELF,
        /** 原版系统或玩家主动操作（合法）。 */
        NATIVE,
        /** 外部写入且无法解释来源（不合法）。 */
        FOREIGN
    }

    /** 允许的外部写入白名单：只按「写入是否经过我们已知的合法通道」判断。 */
    private static final ThreadLocal<Boolean> NATIVE_WRITE = ThreadLocal.withInitial(() -> false);
    /** 每个受保护实体的最近一次外部写入时间，用于识别「刚被外部改过」。 */
    private static final Map<UUID, Long> FOREIGN_WRITE = new ConcurrentHashMap<UUID, Long>();
    /** 字段级快照：只保存我们负责维护的字段。 */
    private static final Map<UUID, Float> LAST_HEALTH = new ConcurrentHashMap<UUID, Float>();
    private static final Map<UUID, Float> LAST_MAX_HEALTH = new ConcurrentHashMap<UUID, Float>();

    /** 标记本次写入来自原版系统或玩家主动操作。 */
    public static void beginNativeWrite() {
        NATIVE_WRITE.set(Boolean.TRUE);
    }

    public static void endNativeWrite() {
        NATIVE_WRITE.set(Boolean.FALSE);
    }

    public static boolean isNativeWrite() {
        return NATIVE_WRITE.get();
    }

    /** 记录一次外部写入（未经解释）。 */
    public static void markForeignWrite(UUID id, long gameTime) {
        if (id == null) return;
        FOREIGN_WRITE.put(id, gameTime);
    }

    /** 最近一次外部写入后的游戏刻；没有则返回 -1。 */
    public static long lastForeignWrite(UUID id) {
        if (id == null) return -1L;
        Long value = FOREIGN_WRITE.get(id);
        return value == null ? -1L : value;
    }

    /** 清除外部写入记录（说明这次变化已被合理解释）。 */
    public static void clearForeignWrite(UUID id) {
        if (id != null) FOREIGN_WRITE.remove(id);
    }

    /** 记录当前正常生命，供最小修复使用。 */
    public static void remember(UUID id, float health, float maxHealth) {
        if (id == null) return;
        if (Float.isFinite(health)) LAST_HEALTH.put(id, health);
        if (Float.isFinite(maxHealth)) LAST_MAX_HEALTH.put(id, maxHealth);
    }

    public static float lastHealth(UUID id) {
        if (id == null) return 0.0F;
        Float value = LAST_HEALTH.get(id);
        return value == null ? 0.0F : value;
    }

    public static float lastMaxHealth(UUID id) {
        if (id == null) return 0.0F;
        Float value = LAST_MAX_HEALTH.get(id);
        return value == null ? 0.0F : value;
    }

    /**
     * 最小修复：只修异常的那一部分，正常部分不动。
     *
     * @return true 表示确实做了修复。
     */
    public static boolean repairHealth(UUID id, float current, float maxHealth) {
        if (id == null) return false;
        float target = Float.isFinite(maxHealth) && maxHealth > 0.0F ? maxHealth : lastMaxHealth(id);
        if (!Float.isFinite(current) || current <= 0.0F) {
            if (target > 0.0F) {
                LAST_HEALTH.put(id, target);
                return true;
            }
            return false;
        }
        LAST_HEALTH.put(id, current);
        return false;
    }

    /** 实体消失时清理。 */
    public static void forget(UUID id) {
        if (id == null) return;
        FOREIGN_WRITE.remove(id);
        LAST_HEALTH.remove(id);
        LAST_MAX_HEALTH.remove(id);
    }

    /** 定期清理。 */
    public static void prune() {
        if (FOREIGN_WRITE.size() > 4096) FOREIGN_WRITE.clear();
        if (LAST_HEALTH.size() > 4096) LAST_HEALTH.clear();
        if (LAST_MAX_HEALTH.size() > 4096) LAST_MAX_HEALTH.clear();
    }
}
