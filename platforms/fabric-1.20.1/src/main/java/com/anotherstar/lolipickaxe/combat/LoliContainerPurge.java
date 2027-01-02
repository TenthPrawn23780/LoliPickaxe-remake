package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 容器级实体清除：把目标实体从世界索引结构中抹掉。
 *
 * <p><b>性能约束</b>（修复保存卡死）：世界对象图里包含数万条目的 chunk/section 映射，
 * 不能对每个被击杀实体做无上限全图遍历。因此本类限制：</p>
 * <ul>
 *   <li>单次调用节点预算（{@code MAX_NODES_PER_CALL}）与每 tick 全局节点预算（{@code MAX_NODES_PER_TICK}）；</li>
 *   <li>深度上限 3；</li>
 *   <li>大 Map/Collection（&gt;256 条）只做 O(1) 键查找，不做全表扫描；</li>
 *   <li>大容器只做定向 remove，不做整体重建。</li>
 * </ul>
 */
public final class LoliContainerPurge {

    private LoliContainerPurge() {}

    private static final java.util.concurrent.atomic.AtomicLong PURGED =
            new java.util.concurrent.atomic.AtomicLong();

    private static final int MAX_DEPTH = 3;
    private static final int MAX_NODES_PER_CALL = 256;
    private static final int MAX_NODES_PER_TICK = 4000;
    private static final int LARGE_CONTAINER = 256;
    private static final int LARGE_REBUILD = 512;

    private static volatile int nodesThisTick;
    private static volatile long tickStamp;

    public static long purgedCount() {
        return PURGED.get();
    }

    /** 每 tick 调用一次，重置本 tick 的节点预算。 */
    public static void beginTick(long gameTime) {
        if (tickStamp != gameTime) {
            tickStamp = gameTime;
            nodesThisTick = 0;
        }
    }

    /** 把目标实体从世界索引结构中抹掉。 */
    public static void purge(Object level, Object target) {
        if (level == null || target == null) return;
        if (nodesThisTick >= MAX_NODES_PER_TICK) return;
        try {
            UUID uuid = readUuid(target);
            int id = readId(target);
            Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            int[] budget = new int[]{Math.min(MAX_NODES_PER_CALL, MAX_NODES_PER_TICK - nodesThisTick)};
            purgeObject(level, uuid, id, target, MAX_DEPTH, seen, budget);
            nodesThisTick += (Math.min(MAX_NODES_PER_CALL, MAX_NODES_PER_TICK - nodesThisTick) - budget[0]);
            PURGED.incrementAndGet();
        } catch (Throwable ignored) {
        }
    }

    private static void purgeObject(Object root, UUID uuid, int id, Object target,
                                    int depth, Set<Object> seen, int[] budget) {
        if (root == null || depth < 0 || root == target || !seen.add(root)) return;
        if (--budget[0] < 0) return;
        if (root instanceof Map) {
            rebuildMap((Map<?, ?>) root, uuid, id, target);
            return;
        }
        if (root instanceof Collection) {
            rebuildCollection((Collection<?>) root, uuid, id, target);
            return;
        }
        if (depth == 0) return;
        for (Field field : allFields(root.getClass())) {
            if (Modifier.isStatic(field.getModifiers())) continue;
            if (budget[0] < 0) return;
            Object value;
            try {
                field.setAccessible(true);
                value = field.get(root);
            } catch (Throwable ignored) {
                continue;
            }
            if (value == null || value == target || value == root) continue;
            if (value instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) value;
                if (containsTarget(map, uuid, id, target)) {
                    Object copy = newMapLike(map);
                    if (copy != null && map.size() <= LARGE_REBUILD) {
                        for (Map.Entry<?, ?> entry : map.entrySet()) {
                            Object entryValue = entry.getValue();
                            if (entryValue == target) continue;
                            if (entryValue != null && holdsTarget(entryValue, uuid, id, target)) continue;
                            putEntry(copy, entry.getKey(), entryValue);
                        }
                        writeBack(field, root, copy);
                    } else {
                        try { map.remove(uuid); } catch (Throwable ignored) {}
                        if (id >= 0) { try { map.remove(id); } catch (Throwable ignored) {} }
                        try { map.remove(target); } catch (Throwable ignored) {}
                    }
                    continue;
                }
                if (map.size() <= LARGE_REBUILD) purgeObject(map, uuid, id, target, depth - 1, seen, budget);
                continue;
            }
            if (value instanceof Collection) {
                Collection<?> collection = (Collection<?>) value;
                if (containsTarget(collection, uuid, id, target)) {
                    if (collection.size() <= LARGE_REBUILD) {
                        Object copy = newCollectionLike(collection);
                        if (copy != null) {
                            for (Object element : collection) {
                                if (element == target) continue;
                                if (element != null && holdsTarget(element, uuid, id, target)) continue;
                                addTo(copy, element);
                            }
                            writeBack(field, root, copy);
                        }
                    } else {
                        try { collection.remove(target); } catch (Throwable ignored) {}
                    }
                    continue;
                }
                if (collection.size() <= LARGE_REBUILD) purgeObject(collection, uuid, id, target, depth - 1, seen, budget);
                continue;
            }
            Class<?> type = value.getClass();
            String name = type.getName();
            if (!name.startsWith("net.minecraft.") && !name.startsWith("com.anotherstar.")) continue;
            if (name.contains("Chunk") || name.contains("Entity") || name.contains("Level")
                    || name.contains("Section") || name.contains("Storage") || name.contains("Manager")
                    || name.contains("Map") || name.contains("Set") || name.contains("List")
                    || name.contains("Getter") || name.contains("Cache")) {
                purgeObject(value, uuid, id, target, depth - 1, seen, budget);
            }
        }
    }

    private static void rebuildMap(Map<?, ?> map, UUID uuid, int id, Object target) {
        if (!containsTarget(map, uuid, id, target)) return;
        if (map.size() > LARGE_REBUILD) {
            try { map.remove(uuid); } catch (Throwable ignored) {}
            if (id >= 0) { try { map.remove(id); } catch (Throwable ignored) {} }
            try { map.remove(target); } catch (Throwable ignored) {}
            return;
        }
        Object copy = newMapLike(map);
        if (copy == null) return;
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object value = entry.getValue();
            if (value == target) continue;
            if (value != null && holdsTarget(value, uuid, id, target)) continue;
            putEntry(copy, entry.getKey(), value);
        }
        try {
            map.clear();
            for (Map.Entry<?, ?> entry : copyMapEntries(copy)) {
                putEntry(map, entry.getKey(), entry.getValue());
            }
        } catch (Throwable ignored) {
        }
    }

    private static void rebuildCollection(Collection<?> collection, UUID uuid, int id, Object target) {
        if (!containsTarget(collection, uuid, id, target)) return;
        if (collection.size() > LARGE_REBUILD) {
            try { collection.remove(target); } catch (Throwable ignored) {}
            return;
        }
        List<Object> kept = new ArrayList<Object>();
        for (Object element : collection) {
            if (element == target) continue;
            if (element != null && holdsTarget(element, uuid, id, target)) continue;
            kept.add(element);
        }
        try {
            collection.clear();
            for (Object element : kept) addTo(collection, element);
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 判定（大容器 O(1)） ---------------- */

    private static boolean containsTarget(Map<?, ?> map, UUID uuid, int id, Object target) {
        if (map.size() > LARGE_CONTAINER) {
            try { if (uuid != null && map.containsKey(uuid)) return true; } catch (Throwable ignored) {}
            try { if (id >= 0 && map.containsKey(id)) return true; } catch (Throwable ignored) {}
            try { if (map.containsKey(target)) return true; } catch (Throwable ignored) {}
            return false;
        }
        try {
            for (Map.Entry<?, ?> entry : map.entrySet()) {
                Object key = entry.getKey();
                Object value = entry.getValue();
                if (value == target || key == target) return true;
                if (uuid != null && uuid.equals(key)) return true;
                if (id >= 0 && key instanceof Number && ((Number) key).intValue() == id) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean containsTarget(Collection<?> collection, UUID uuid, int id, Object target) {
        if (collection.size() > LARGE_CONTAINER) {
            try {
                if (collection.contains(target)) return true;
                if (uuid != null && collection.contains(uuid)) return true;
            } catch (Throwable ignored) {
            }
            return false;
        }
        try {
            for (Object value : collection) {
                if (value == target) return true;
                if (uuid != null && uuid.equals(value)) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean holdsTarget(Object value, UUID uuid, int id, Object target) {
        if (value == target) return true;
        if (value instanceof Map) return containsTarget((Map<?, ?>) value, uuid, id, target);
        if (value instanceof Collection) return containsTarget((Collection<?>) value, uuid, id, target);
        return false;
    }

    private static Object newMapLike(Map<?, ?> source) {
        try {
            java.lang.reflect.Constructor<?> c = source.getClass().getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (Throwable ignored) {
        }
        try {
            if (source instanceof java.util.LinkedHashMap) return new java.util.LinkedHashMap<Object, Object>();
            if (source instanceof java.util.concurrent.ConcurrentHashMap) return new java.util.concurrent.ConcurrentHashMap<Object, Object>();
            return new java.util.HashMap<Object, Object>();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object newCollectionLike(Collection<?> source) {
        try {
            java.lang.reflect.Constructor<?> c = source.getClass().getDeclaredConstructor();
            c.setAccessible(true);
            return c.newInstance();
        } catch (Throwable ignored) {
        }
        try {
            if (source instanceof java.util.LinkedHashSet) return new java.util.LinkedHashSet<Object>();
            return new java.util.ArrayList<Object>();
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void putEntry(Object copy, Object key, Object value) {
        try { ((Map) copy).put(key, value); } catch (Throwable ignored) {}
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(Object copy, Object value) {
        try { ((Collection) copy).add(value); } catch (Throwable ignored) {}
    }

    private static List<Map.Entry<?, ?>> copyMapEntries(Object copy) {
        List<Map.Entry<?, ?>> list = new ArrayList<Map.Entry<?, ?>>();
        if (copy instanceof Map) {
            for (Map.Entry<?, ?> e : ((Map<?, ?>) copy).entrySet()) list.add(e);
        }
        return list;
    }

    private static void writeBack(Field field, Object root, Object value) {
        try { field.set(root, value); } catch (Throwable ignored) {}
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) list.add(f);
            } catch (Throwable ignored) {
            }
        }
        return list;
    }

    private static UUID readUuid(Object entity) {
        try {
            for (String n : new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v instanceof UUID) return (UUID) v;
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static int readId(Object entity) {
        try {
            for (String n : new String[]{"getId", "getEntityId", "m_19879_", "func_145782_y"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v instanceof Number) return ((Number) v).intValue();
                } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        return -1;
    }
}
