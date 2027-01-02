package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 完整清除：把目标从世界的所有容器/索引里抹掉。
 *
 * <p><b>性能约束</b>：世界对象图含数万条目的 chunk/section 映射，因此：</p>
 * <ul>
 *   <li>单次调用节点预算 512、每 tick 全局预算 4000（与容器清除共享风格）；</li>
 *   <li>深度上限 3；</li>
 *   <li>大 Map/Collection（&gt;256 条）只做 O(1) 键查找，不做全表扫描；</li>
 *   <li>大容器只做定向 remove，不做整体重建。</li>
 * </ul>
 */
public final class LoliFullPurge {

    private LoliFullPurge() {}

    private static final int MAX_DEPTH = 3;
    private static final int MAX_NODES_PER_CALL = 512;
    private static final int MAX_NODES_PER_TICK = 4000;
    private static final int LARGE_CONTAINER = 256;
    private static final int LARGE_REBUILD = 512;

    private static volatile int nodesThisTick;
    private static volatile long tickStamp;

    public static void beginTick(long gameTime) {
        if (tickStamp != gameTime) {
            tickStamp = gameTime;
            nodesThisTick = 0;
        }
    }

    /** 结果：是否发生了任何清理。 */
    public static boolean purge(Object level, Object entity) {
        if (level == null || entity == null) return false;
        if (nodesThisTick >= MAX_NODES_PER_TICK) return false;
        boolean changed = false;
        try {
            UUID uuid = readUuid(entity);
            int id = readId(entity);
            changed |= invokeRemoval(level, entity);
            Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            int[] budget = new int[]{Math.min(MAX_NODES_PER_CALL, MAX_NODES_PER_TICK - nodesThisTick)};
            int startBudget = budget[0];
            changed |= purgeObject(level, uuid, id, entity, MAX_DEPTH, seen, budget);
            nodesThisTick += (startBudget - budget[0]);
        } catch (Throwable ignored) {
        }
        return changed;
    }

    private static boolean invokeRemoval(Object level, Object entity) {
        boolean changed = false;
        try {
            changed |= callRemoval(level, entity);
            for (String fieldName : new String[]{"chunkSource", "entityManager", "entityTickList",
                    "visibleEntityStorage", "sectionStorage", "knownUuids", "navigatingMobs"}) {
                Object holder = getField(level, fieldName);
                if (holder != null) changed |= callRemoval(holder, entity);
            }
            for (Field f : allFields(level.getClass())) {
                try {
                    f.setAccessible(true);
                    Object v = f.get(level);
                    if (v == null || v == entity) continue;
                    String cn = v.getClass().getName();
                    if (cn.contains("ChunkMap") || cn.contains("EntityLookup") || cn.contains("EntityTickList")
                            || cn.contains("EntitySectionStorage") || cn.contains("PersistentEntitySectionManager")
                            || cn.contains("ServerChunkCache") || cn.contains("LevelEntityGetter")) {
                        changed |= callRemoval(v, entity);
                    }
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return changed;
    }

    private static boolean callRemoval(Object holder, Object entity) {
        if (holder == null || entity == null) return false;
        boolean changed = false;
        for (Method m : holder.getClass().getMethods()) {
            String name = m.getName();
            if (m.getParameterCount() != 1) continue;
            Class<?> p = m.getParameterTypes()[0];
            if (!p.isAssignableFrom(entity.getClass()) && p != Object.class) continue;
            boolean candidate = name.equals("remove") || name.equals("removeEntity") || name.equals("removeFromLookup")
                    || name.startsWith("m_") || name.startsWith("func_");
            if (!candidate) continue;
            try {
                m.setAccessible(true);
                m.invoke(holder, entity);
                changed = true;
            } catch (Throwable ignored) {
            }
        }
        return changed;
    }

    private static boolean purgeObject(Object root, UUID uuid, int id, Object target,
                                       int depth, Set<Object> seen, int[] budget) {
        if (root == null || depth < 0 || root == target || !seen.add(root)) return false;
        if (--budget[0] < 0) return false;
        boolean changed = false;
        if (root instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) root;
            if (containsTarget(map, uuid, id, target)) changed |= rebuildMap(map, uuid, id, target);
            return changed;
        }
        if (root instanceof Collection) {
            Collection<?> c = (Collection<?>) root;
            if (containsTarget(c, uuid, id, target)) changed |= rebuildCollection(c, uuid, id, target);
            return changed;
        }
        if (depth == 0) return false;
        for (Field f : allFields(root.getClass())) {
            if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
            if (budget[0] < 0) break;
            Object value;
            try {
                f.setAccessible(true);
                value = f.get(root);
            } catch (Throwable ignored) {
                continue;
            }
            if (value == null || value == target || value == root) continue;
            if (value instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) value;
                if (containsTarget(map, uuid, id, target)) {
                    if (map.size() <= LARGE_REBUILD) {
                        Object copy = newMapLike(map);
                        if (copy != null) {
                            for (Map.Entry<?, ?> e : map.entrySet()) {
                                Object ev = e.getValue();
                                if (ev == target) continue;
                                if (ev != null && holdsTarget(ev, uuid, id, target)) continue;
                                putEntry(copy, e.getKey(), ev);
                            }
                            try { f.set(root, copy); changed = true; } catch (Throwable ignored) {}
                        }
                    } else {
                        try { map.remove(uuid); changed = true; } catch (Throwable ignored) {}
                        if (id >= 0) { try { map.remove(id); changed = true; } catch (Throwable ignored) {} }
                        try { map.remove(target); changed = true; } catch (Throwable ignored) {}
                    }
                } else if (map.size() <= LARGE_REBUILD) {
                    changed |= purgeObject(map, uuid, id, target, depth - 1, seen, budget);
                }
                continue;
            }
            if (value instanceof Collection) {
                Collection<?> col = (Collection<?>) value;
                if (containsTarget(col, uuid, id, target)) {
                    if (col.size() <= LARGE_REBUILD) {
                        Object copy = newCollectionLike(col);
                        if (copy != null) {
                            for (Object el : col) {
                                if (el == target) continue;
                                if (el != null && holdsTarget(el, uuid, id, target)) continue;
                                addTo(copy, el);
                            }
                            try { f.set(root, copy); changed = true; } catch (Throwable ignored) {}
                        }
                    } else {
                        try { col.remove(target); changed = true; } catch (Throwable ignored) {}
                    }
                } else if (col.size() <= LARGE_REBUILD) {
                    changed |= purgeObject(col, uuid, id, target, depth - 1, seen, budget);
                }
                continue;
            }
            String cn = value.getClass().getName();
            if (!cn.startsWith("net.minecraft.") && !cn.startsWith("com.anotherstar.")
                    && !cn.startsWith("com.mojang.")) continue;
            if (cn.contains("Chunk") || cn.contains("Entity") || cn.contains("Level")
                    || cn.contains("Section") || cn.contains("Storage") || cn.contains("Manager")
                    || cn.contains("Map") || cn.contains("Set") || cn.contains("List")
                    || cn.contains("Lookup") || cn.contains("Getter") || cn.contains("Cache")) {
                changed |= purgeObject(value, uuid, id, target, depth - 1, seen, budget);
            }
        }
        return changed;
    }

    private static boolean rebuildMap(Map<?, ?> map, UUID uuid, int id, Object target) {
        boolean changed = false;
        if (map.size() > LARGE_REBUILD) {
            try { map.remove(uuid); changed = true; } catch (Throwable ignored) {}
            if (id >= 0) { try { map.remove(id); changed = true; } catch (Throwable ignored) {} }
            try { map.remove(target); changed = true; } catch (Throwable ignored) {}
            return changed;
        }
        try {
            Iterator<?> it = map.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
                if (e.getValue() == target || e.getKey() == target
                        || (uuid != null && uuid.equals(e.getKey()))) {
                    it.remove();
                    changed = true;
                }
            }
        } catch (Throwable ignored) {
        }
        return changed;
    }

    private static boolean rebuildCollection(Collection<?> c, UUID uuid, int id, Object target) {
        boolean changed = false;
        if (c.size() > LARGE_REBUILD) {
            try { c.remove(target); changed = true; } catch (Throwable ignored) {}
            return changed;
        }
        try {
            Iterator<?> it = c.iterator();
            while (it.hasNext()) {
                Object el = it.next();
                if (el == target || (uuid != null && uuid.equals(el))) {
                    it.remove();
                    changed = true;
                }
            }
        } catch (Throwable ignored) {
        }
        return changed;
    }

    private static boolean containsTarget(Map<?, ?> map, UUID uuid, int id, Object target) {
        if (map.size() > LARGE_CONTAINER) {
            try { if (uuid != null && map.containsKey(uuid)) return true; } catch (Throwable ignored) {}
            try { if (id >= 0 && map.containsKey(id)) return true; } catch (Throwable ignored) {}
            try { if (map.containsKey(target)) return true; } catch (Throwable ignored) {}
            return false;
        }
        try {
            for (Map.Entry<?, ?> e : map.entrySet()) {
                if (e.getValue() == target || e.getKey() == target) return true;
                if (uuid != null && uuid.equals(e.getKey())) return true;
                if (id >= 0 && e.getKey() instanceof Number && ((Number) e.getKey()).intValue() == id) return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean containsTarget(Collection<?> c, UUID uuid, int id, Object target) {
        if (c.size() > LARGE_CONTAINER) {
            try {
                if (c.contains(target)) return true;
                if (uuid != null && c.contains(uuid)) return true;
            } catch (Throwable ignored) {
            }
            return false;
        }
        try {
            for (Object el : c) {
                if (el == target) return true;
                if (uuid != null && uuid.equals(el)) return true;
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

    private static Object getField(Object obj, String name) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f == null) return null;
            f.setAccessible(true);
            return f.get(obj);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
        return null;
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
