package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 同步数据影子表：权威血量/最大血量影子副本。
 *
 * <p>服务端写入时记录影子；读取时优先返回影子值，
 * 使外部对 SynchedEntityData 的改写无法影响权威判定。</p>
 */
public final class LoliSyncShadow {

    private LoliSyncShadow() {}

    private static final Map<UUID, Float> HEALTH = new ConcurrentHashMap<UUID, Float>();
    private static final Map<UUID, Float> MAX_HEALTH = new ConcurrentHashMap<UUID, Float>();
    private static final int MAX_ENTRIES = 4096;

    public static void setHealth(UUID id, float value) {
        if (id == null || !Float.isFinite(value)) return;
        if (HEALTH.size() > MAX_ENTRIES) HEALTH.clear();
        HEALTH.put(id, value);
    }

    public static Float health(UUID id) {
        return id == null ? null : HEALTH.get(id);
    }

    public static boolean hasHealth(UUID id) {
        return id != null && HEALTH.containsKey(id);
    }

    public static void setMaxHealth(UUID id, float value) {
        if (id == null || !Float.isFinite(value)) return;
        if (MAX_HEALTH.size() > MAX_ENTRIES) MAX_HEALTH.clear();
        MAX_HEALTH.put(id, value);
    }

    public static Float maxHealth(UUID id) {
        return id == null ? null : MAX_HEALTH.get(id);
    }

    public static void remove(UUID id) {
        if (id == null) return;
        HEALTH.remove(id);
        MAX_HEALTH.remove(id);
    }

    public static void prune() {
        if (HEALTH.size() > MAX_ENTRIES) HEALTH.clear();
        if (MAX_HEALTH.size() > MAX_ENTRIES) MAX_HEALTH.clear();
    }
}
