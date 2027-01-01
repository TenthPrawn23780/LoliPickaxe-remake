package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 容器级实体清除：用「重建集合 + 写回字段」的方式把实体从世界索引中彻底抹掉。
 *
 * <p><b>为什么必须重建集合</b>：某些实现会替换实体的集合容器（换成自己的
 * {@code Map}/{@code Set} 子类）并在其中拦截 {@code remove}，
 * 使常规的 {@code collection.remove(entity)} 静默失效。
 * 只调用 {@code remove} 会出现「服务端已标记移除，但实体仍在世界里」的假清除。</p>
 *
 * <p><b>本类的做法</b>：遍历世界对象图，对每一个持有目标的容器，
 * 构造一个<strong>新的同类容器</strong>（不含目标），再把新容器
 * <strong>写回持有它的字段</strong>。
 * 这样无论原容器是否拦截 {@code remove}，目标都不在其中。</p>
 *
 * <p>依据的是「实体必须从所有索引结构中消失」这一通用技术条件，
 * 不识别任何实现的身份，也不引用其它模组的类。</p>
 */
public final class LoliContainerPurge {

    private LoliContainerPurge() {}

    private static final java.util.concurrent.atomic.AtomicLong PURGED =
            new java.util.concurrent.atomic.AtomicLong();

    public static long purgedCount() {
        return PURGED.get();
    }

    /**
     * 把目标实体从世界的一切索引结构中抹掉。
     */
    public static void purge(Object level, Object target) {
        if (level == null || target == null) return;
        try {
            UUID uuid = readUuid(target);
            int id = readId(target);
            Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            purgeObject(level, uuid, id, target, 5, seen);
            PURGED.incrementAndGet();
        } catch (Throwable ignored) {
        }
    }

    /**
     * 遍历一个对象：把它的集合/映射字段重建为不含目标的版本。
     */
    private static void purgeObject(Object root, UUID uuid, int id, Object target,
                                    int depth, Set<Object> seen) {
        if (root == null || depth < 0 || root == target || !seen.add(root)) return;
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
                if (!containsTarget(map, uuid, id, target)) {
                    // 映射本身不含目标，但它的值里可能还装着含目标的容器。
                    purgeObject(map, uuid, id, target, depth - 1, seen);
                    continue;
                }
                Object copy = newMapLike(map);
                if (copy == null) continue;
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    Object entryValue = entry.getValue();
                    if (entryValue == target) continue;
                    if (entryValue != null && holdsTarget(entryValue, uuid, id, target)) continue;
                    putEntry(copy, entry.getKey(), entryValue);
                }
                writeBack(field, root, copy);
                continue;
            }
            if (value instanceof Collection) {
                Collection<?> collection = (Collection<?>) value;
                if (!containsTarget(collection, uuid, id, target)) {
                    purgeObject(collection, uuid, id, target, depth - 1, seen);
                    continue;
                }
                Object copy = newCollectionLike(collection);
                if (copy == null) continue;
                for (Object element : collection) {
                    if (element == target) continue;
                    if (element != null && holdsTarget(element, uuid, id, target)) continue;
                    addTo(copy, element);
                }
                writeBack(field, root, copy);
                continue;
            }
            // 沿对象图继续下钻，但只走可能通向实体索引的分支。
            Class<?> type = value.getClass();
            String name = type.getName();
            if (!name.startsWith("net.minecraft.") && !name.startsWith("com.anotherstar.")) continue;
            if (name.contains("Chunk") || name.contains("Entity") || name.contains("Level")
                    || name.contains("Section") || name.contains("Storage") || name.contains("Manager")
                    || name.contains("Map") || name.contains("Set") || name.contains("List")
                    || name.contains("Getter") || name.contains("Cache")) {
                purgeObject(value, uuid, id, target, depth - 1, seen);
            }
        }
    }

    /** 集合/映射的兜底重建（用于顶层传入的容器）。 */
    private static void rebuildMap(Map<?, ?> map, UUID uuid, int id, Object target) {
        if (!containsTarget(map, uuid, id, target)) return;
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

    /* ---------------- 判定 ---------------- */

    private static boolean containsTarget(Map<?, ?> map, UUID uuid, int id, Object target) {
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            Object key = entry.getKey();
            Object value = entry.getValue();
            if (value == target || key == target) return true;
            if (uuid != null && uuid.equals(key)) return true;
            if (id >= 0 && key instanceof Number && ((Number) key).intValue() == id) return true;
        }
        return false;
    }

    private static boolean containsTarget(Collection<?> collection, UUID uuid, int id, Object target) {
        for (Object value : collection) {
            if (value == target) return true;
            if (uuid != null && uuid.equals(value)) return true;
        }
        return false;
    }

    /** 该对象（可能是容器）内部是否直接装着目标。 */
    private static boolean holdsTarget(Object value, UUID uuid, int id, Object target) {
        if (value == target) return true;
        if (value instanceof Map) return containsTarget((Map<?, ?>) value, uuid, id, target);
        if (value instanceof Collection) return containsTarget((Collection<?>) value, uuid, id, target);
        return false;
    }

    /* ---------------- 容器构造与写回 ---------------- */

    private static Object newMapLike(Map<?, ?> source) {
        try {
            Class<?> type = source.getClass();
            if (Modifier.isAbstract(type.getModifiers())) {
                if (type.isInterface()) return new java.util.HashMap<Object, Object>();
                return null;
            }
            try {
                java.lang.reflect.Constructor<?> ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                return ctor.newInstance();
            } catch (Throwable ignored) {
            }
            if (source instanceof java.util.LinkedHashMap) return new java.util.LinkedHashMap<Object, Object>();
            if (source instanceof java.util.concurrent.ConcurrentHashMap) {
                return new java.util.concurrent.ConcurrentHashMap<Object, Object>();
            }
            return new java.util.HashMap<Object, Object>();
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object newCollectionLike(Collection<?> source) {
        try {
            Class<?> type = source.getClass();
            if (Modifier.isAbstract(type.getModifiers())) {
                if (type.isInterface()) return new java.util.ArrayList<Object>();
                return null;
            }
            try {
                java.lang.reflect.Constructor<?> ctor = type.getDeclaredConstructor();
                ctor.setAccessible(true);
                return ctor.newInstance();
            } catch (Throwable ignored) {
            }
            if (source instanceof java.util.LinkedHashSet) return new java.util.LinkedHashSet<Object>();
            return new java.util.ArrayList<Object>();
        } catch (Throwable ignored) {
            return null;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void putEntry(Object copy, Object key, Object value) {
        try {
            ((Map) copy).put(key, value);
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static void addTo(Object copy, Object value) {
        try {
            ((Collection) copy).add(value);
        } catch (Throwable ignored) {
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<Map.Entry<?, ?>> copyMapEntries(Object map) {
        try {
            return new ArrayList<Map.Entry<?, ?>>(((Map) map).entrySet());
        } catch (Throwable ignored) {
            return new ArrayList<Map.Entry<?, ?>>();
        }
    }

    /** 把新容器写回字段。 */
    private static void writeBack(Field field, Object owner, Object copy) {
        try {
            field.set(owner, copy);
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 反射工具 ---------------- */

    private static UUID readUuid(Object entity) {
        try {
            Method m = entity.getClass().getMethod("getUUID");
            Object v = m.invoke(entity);
            return v instanceof UUID ? (UUID) v : null;
        } catch (Throwable ignored) {
        }
        try {
            Method m = entity.getClass().getMethod("getUniqueID");
            Object v = m.invoke(entity);
            return v instanceof UUID ? (UUID) v : null;
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static int readId(Object entity) {
        try {
            Method m = entity.getClass().getMethod("getId");
            Object v = m.invoke(entity);
            return v instanceof Number ? ((Number) v).intValue() : -1;
        } catch (Throwable ignored) {
        }
        try {
            Method m = entity.getClass().getMethod("getEntityId");
            Object v = m.invoke(entity);
            return v instanceof Number ? ((Number) v).intValue() : -1;
        } catch (Throwable ignored) {
        }
        return -1;
    }

    private static java.util.List<Field> allFields(Class<?> type) {
        java.util.List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) list.add(f);
            } catch (Throwable ignored) {
            }
        }
        return list;
    }
}
