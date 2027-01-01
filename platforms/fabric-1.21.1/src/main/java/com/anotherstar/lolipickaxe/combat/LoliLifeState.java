package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生命代次与状态快照。
 *
 * <p>核心思想：同一个 UUID 可以对应多次生命（死亡后重生、重新加入世界、实体被重建）。
 * 任何跨游戏刻的判定都必须带上「生命代次」，否则旧任务会错误作用到新生命上。</p>
 *
 * <p>本类只依赖 UUID，不含任何版本相关 API，8 个平台共用同一份实现。</p>
 */
public final class LoliLifeState {

    private LoliLifeState() {}

    /** 生命代次：实体进入一次新生命时递增。 */
    private static final Map<UUID, Long> EPOCH = new ConcurrentHashMap<UUID, Long>();
    /** 最近一次确认正常的生命快照。 */
    private static final Map<UUID, Snapshot> SNAPSHOTS = new ConcurrentHashMap<UUID, Snapshot>();

    /** 快照：只保存我们负责维护的字段，不复制整个玩家数据。 */
    public static final class Snapshot {
        public final float health;
        public final float maxHealth;
        public final long gameTime;

        Snapshot(float health, float maxHealth, long gameTime) {
            this.health = health;
            this.maxHealth = maxHealth;
            this.gameTime = gameTime;
        }
    }

    /** 当前生命代次；从未见过时视为 1。 */
    public static long epoch(UUID id) {
        if (id == null) return 1L;
        Long value = EPOCH.get(id);
        return value == null ? 1L : value;
    }

    /** 进入新生命：代次递增，并清除旧快照（避免旧生命状态污染新生命）。 */
    public static long bump(UUID id) {
        if (id == null) return 1L;
        long next = epoch(id) + 1L;
        EPOCH.put(id, next);
        SNAPSHOTS.remove(id);
        return next;
    }

    /** 代次是否仍然一致。 */
    public static boolean sameEpoch(UUID id, long expected) {
        return epoch(id) == expected;
    }

    /** 记录一次确认正常的生命状态。 */
    public static void snapshot(UUID id, float health, float maxHealth, long gameTime) {
        if (id == null) return;
        if (!Float.isFinite(health) || !Float.isFinite(maxHealth)) return;
        SNAPSHOTS.put(id, new Snapshot(Math.max(0.0F, health), Math.max(0.0F, maxHealth), gameTime));
    }

    /** 读取最近一次正常快照；没有则返回 null。 */
    public static Snapshot snapshot(UUID id) {
        return id == null ? null : SNAPSHOTS.get(id);
    }

    /** 实体消失时清理，避免长期运行后账本无限增长。 */
    public static void forget(UUID id) {
        if (id == null) return;
        EPOCH.remove(id);
        SNAPSHOTS.remove(id);
    }

    /** 定期清理过量数据。 */
    public static void prune() {
        if (EPOCH.size() > 4096) EPOCH.clear();
        if (SNAPSHOTS.size() > 4096) SNAPSHOTS.clear();
    }
}
