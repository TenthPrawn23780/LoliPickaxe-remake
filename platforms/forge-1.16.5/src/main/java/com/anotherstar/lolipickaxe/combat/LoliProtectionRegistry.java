package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 保护资格独立生命周期。
 *
 * <p>保护资格不再依赖「每次 tick 重新检查背包」，而是由独立记录维护：
 * 何时获得、何时有效、何时暂停、何时正常结束。</p>
 *
 * <p>这样即使对方临时让背包检查、物品读取失效，保护也不会立刻消失；
 * 同时保留明确的解除入口（玩家主动关闭神器、服务器管理）。</p>
 */
public final class LoliProtectionRegistry {

    private LoliProtectionRegistry() {}

    /** 保护记录。 */
    public static final class Entry {
        public final UUID owner;
        public final long activatedAt;
        public final long revision;
        public volatile boolean suspended;

        Entry(UUID owner, long activatedAt, long revision) {
            this.owner = owner;
            this.activatedAt = activatedAt;
            this.revision = revision;
        }
    }

    private static final Map<UUID, Entry> ENTRIES = new ConcurrentHashMap<UUID, Entry>();
    /** 需要复核的实体：只有这批才需要重新判定资格。 */
    private static final java.util.Set<UUID> PENDING = ConcurrentHashMap.newKeySet();

    /** 授予保护资格。 */
    public static void grant(UUID owner, long gameTime) {
        if (owner == null) return;
        ENTRIES.computeIfAbsent(owner, id -> new Entry(id, gameTime, 1L));
    }

    /** 撤销保护资格（明确的解除入口）。 */
    public static void revoke(UUID owner) {
        if (owner == null) return;
        ENTRIES.remove(owner);
        PENDING.remove(owner);
    }

    /** 是否持有有效保护资格。 */
    public static boolean has(UUID owner) {
        if (owner == null) return false;
        Entry entry = ENTRIES.get(owner);
        if (entry == null) return false;
        return !entry.suspended;
    }

    /** 暂停保护（临时性失效，不等于永久解除）。 */
    public static void suspend(UUID owner) {
        Entry entry = ENTRIES.get(owner);
        if (entry != null) entry.suspended = true;
    }

    /** 恢复保护。 */
    public static void resume(UUID owner) {
        Entry entry = ENTRIES.get(owner);
        if (entry != null) entry.suspended = false;
    }

    /** 标记需要重新复核资格。 */
    public static void markPending(UUID owner) {
        if (owner != null) PENDING.add(owner);
    }

    /** 取出待复核集合并清空。 */
    public static java.util.Set<UUID> takePending() {
        java.util.Set<UUID> pending = new java.util.HashSet<UUID>(PENDING);
        PENDING.clear();
        return pending;
    }

    /** 实体离线时清理。 */
    public static void forget(UUID owner) {
        if (owner == null) return;
        ENTRIES.remove(owner);
        PENDING.remove(owner);
    }

    /** 定期清理。 */
    public static void prune() {
        if (ENTRIES.size() > 4096) ENTRIES.clear();
    }
}
