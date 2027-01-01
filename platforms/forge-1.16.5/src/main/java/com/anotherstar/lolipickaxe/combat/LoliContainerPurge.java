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
 * 容器级实体清除（1.16.5）：重建世界索引容器并写回字段，绕过被拦截的 remove。
 */
public final class LoliContainerPurge {

    private LoliContainerPurge() {}

    public static void purge(Object level, Object target) {
        if (level == null || target == null) return;
        try {
            UUID uuid = readUuid(target);
            int id = readId(target);
            Set<Object> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            purgeObject(level, uuid, id, target, 5, seen);
        } catch (Throwable ignored) {
        }
    }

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
            Class<?> type = value.getClass();
            String name = type.getName();
            if (!name.startsWith("net.minecraft.") && !name.startsWith("com.anotherstar.")) continue;
            if (name.contains("Chunk") || name.contains("Entity") || name.contains("World")
                    || name.contains("Level") || name.contains("Section") || name.contains("Storage")
                    || name.contains("Manager") || name.contains("Map") || name.contains("Set")
                    || name.contains("List") || name.contains("Getter") || name.contains("Cache")) {
                purgeObject(value, uuid, id, target, depth - 1, seen);
            }
        }
    }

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

    private static boolean holdsTarget(Object value, UUID uuid, int id, Object target) {
        if (value == target) return true;
        if (value instanceof Map) return containsTarget((Map<?, ?>) value, uuid, id, target);
        if (value instanceof Collection) return containsTarget((Collection<?>) value, uuid, id, target);
        return false;
    }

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

    private static void writeBack(Field field, Object owner, Object copy) {
        try {
            field.set(owner, copy);
        } catch (Throwable ignored) {
        }
    }

    private static UUID readUuid(Object entity) {
        for (String name : new String[]{"getUniqueID", "getUUID"}) {
            try {
                Method m = entity.getClass().getMethod(name);
                Object v = m.invoke(entity);
                if (v instanceof UUID) return (UUID) v;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static int readId(Object entity) {
        for (String name : new String[]{"getEntityId", "getId"}) {
            try {
                Method m = entity.getClass().getMethod(name);
                Object v = m.invoke(entity);
                if (v instanceof Number) return ((Number) v).intValue();
            } catch (Throwable ignored) {
            }
        }
        return -1;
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
}
