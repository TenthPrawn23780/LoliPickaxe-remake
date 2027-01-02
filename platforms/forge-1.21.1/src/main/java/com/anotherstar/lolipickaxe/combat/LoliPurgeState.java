package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 墓碑状态机：所有「是否已判死」的唯一来源。
 *
 * <p>实例 UUID 一旦被判死就进入墓碑；如果同一 UUID 反复「复活」，
 * 计数达到阈值后升级为类型级封杀（该实体类型之后出生即判死）。
 * 这依据的是「复活次数」这一通用条件，不识别任何实现身份。</p>
 */
public final class LoliPurgeState {

    private LoliPurgeState() {}

    private static final int MAX_ENTRIES = 8192;
    private static final int REVIVE_ESCALATE = 3;

    private static final Map<UUID, Long> DEAD_UUIDS = new ConcurrentHashMap<UUID, Long>();
    private static final Map<UUID, Integer> REVIVE_HITS = new ConcurrentHashMap<UUID, Integer>();
    private static final Set<Class<?>> BANNED_TYPES = ConcurrentHashMap.newKeySet();

    /** 标记目标已判死。 */
    public static void mark(UUID id) {
        if (id == null) return;
        if (DEAD_UUIDS.size() > MAX_ENTRIES) DEAD_UUIDS.clear();
        DEAD_UUIDS.put(id, 1L);
    }

    /** 目标是否已判死。 */
    public static boolean isDead(UUID id) {
        return id != null && DEAD_UUIDS.containsKey(id);
    }

    /** 目标是否已判死（对象）。 */
    public static boolean isDead(Object entity) {
        UUID id = uuid(entity);
        if (id != null && DEAD_UUIDS.containsKey(id)) return true;
        return entity != null && BANNED_TYPES.contains(entity.getClass());
    }

    /** 目标复活了一次：计数到阈值后把它的类型加入封杀。 */
    public static void noteRevive(UUID id, Object entity) {
        if (id == null) return;
        Integer hits = REVIVE_HITS.merge(id, 1, Integer::sum);
        if (hits >= REVIVE_ESCALATE && entity != null) {
            BANNED_TYPES.add(entity.getClass());
            REVIVE_HITS.remove(id);
        }
    }

    /** 该类型是否被封杀（出生即判死）。 */
    public static boolean isBannedType(Class<?> type) {
        return type != null && BANNED_TYPES.contains(type);
    }

    /** 目标类型是否被封杀。 */
    public static boolean isBannedType(Object entity) {
        return entity != null && BANNED_TYPES.contains(entity.getClass());
    }

    public static void prune(long gameTime) {
        if (DEAD_UUIDS.size() > MAX_ENTRIES) DEAD_UUIDS.clear();
        if (REVIVE_HITS.size() > MAX_ENTRIES) REVIVE_HITS.clear();
        if (BANNED_TYPES.size() > 4096) BANNED_TYPES.clear();
    }

    public static void clear() {
        DEAD_UUIDS.clear();
        REVIVE_HITS.clear();
        BANNED_TYPES.clear();
    }

    private static UUID uuid(Object entity) {
        if (entity == null) return null;
        try {
            for (String name : new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"}) {
                try {
                    Object v = entity.getClass().getMethod(name).invoke(entity);
                    if (v instanceof UUID) return (UUID) v;
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
