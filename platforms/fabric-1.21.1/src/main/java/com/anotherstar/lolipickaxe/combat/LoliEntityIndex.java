package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 实体索引定向清除：直接操作世界的实体查找表、区块 section 存储、tick 表与追踪表。
 *
 * <p>只依据 Minecraft 引擎通用容器结构与鸭子类型字段处理，不按模组身份/类名过滤；
 * 目的是绕过被第三方模组拦截的 remove 回调，让死亡/移除在服务端和客户端都真正生效。</p>
 */
public final class LoliEntityIndex {

    private LoliEntityIndex() {}

    private static final int MAX_DEPTH = 8;
    private static final int MAX_BUDGET = 20000;

    public static void purge(Object level, Object entity) {
        if (level == null || entity == null) return;
        try {
            UUID uuid = uuidOf(entity);
            int id = idOf(entity);
            Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            purgeNode(level, entity, uuid, id, 0, seen, new int[]{MAX_BUDGET});
        } catch (Throwable ignored) {
        }
    }

    private static void purgeNode(Object root, Object target, UUID uuid, int id,
                                  int depth, Set<Object> seen, int[] budget) {
        if (root == null || depth > MAX_DEPTH || budget[0] <= 0) return;
        if (root == target || !seen.add(root)) return;
        budget[0]--;
        if (root instanceof Map) {
            purgeMap((Map<?, ?>) root, target, uuid, id, depth, seen, budget);
            return;
        }
        String cn = root.getClass().getName();
        if (cn.contains("ClassInstanceMultiMap")) {
            purgeMultiMap(root, target);
            return;
        }
        if (root instanceof Collection) {
            purgeCollection((Collection<?>) root, target, uuid, id, depth, seen, budget);
            return;
        }
        if (cn.contains("EntitySectionStorage")) {
            purgeSectionStorage(root, target, uuid, id, depth, seen, budget);
            return;
        }
        if (!(cn.startsWith("net.minecraft.") || cn.startsWith("com.anotherstar.")
                || cn.startsWith("com.mojang."))) return;
        for (Field f : allFields(root.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (budget[0] <= 0) return;
            Object value;
            try {
                f.setAccessible(true);
                value = f.get(root);
            } catch (Throwable ignored) {
                continue;
            }
            if (value == null || value == target || value == root) continue;
            if (value instanceof Map || value instanceof Collection) {
                purgeNode(value, target, uuid, id, depth + 1, seen, budget);
            } else if (isInteresting(value.getClass().getName())) {
                purgeNode(value, target, uuid, id, depth + 1, seen, budget);
            }
        }
    }

    private static boolean isInteresting(String cn) {
        return cn.contains("EntitySection") || cn.contains("EntityLookup")
                || cn.contains("EntityTickList") || cn.contains("PersistentEntitySectionManager")
                || cn.contains("ServerChunkCache") || cn.contains("ChunkMap")
                || cn.contains("ClassInstanceMultiMap") || cn.contains("TransientEntitySectionManager");
    }

    private static void purgeMap(Map<?, ?> map, Object target, UUID uuid, int id,
                                 int depth, Set<Object> seen, int[] budget) {
        try { if (id >= 0) map.remove(Integer.valueOf(id)); } catch (Throwable ignored) {}
        try { if (uuid != null) map.remove(uuid); } catch (Throwable ignored) {}
        try { map.remove(target); } catch (Throwable ignored) {}
        int size;
        try { size = map.size(); } catch (Throwable t) { return; }
        if (size > 4096 || depth >= MAX_DEPTH) {
            // 大表只做 O(1) 键查找；仍检查是否为整数键实体表（id 已移除）。
            return;
        }
        List<Map.Entry<?, ?>> entries = new ArrayList<Map.Entry<?, ?>>();
        try {
            for (Map.Entry<?, ?> e : map.entrySet()) entries.add(e);
        } catch (Throwable ignored) {
            return;
        }
        for (Map.Entry<?, ?> e : entries) {
            if (budget[0] <= 0) return;
            Object v = e.getValue();
            if (v == target) {
                try { map.remove(e.getKey()); } catch (Throwable ignored) {}
                continue;
            }
            if (v == null) continue;
            if (holdsDirectly(v, target)) {
                try { map.remove(e.getKey()); } catch (Throwable ignored) {}
                continue;
            }
            if (v instanceof Map || v instanceof Collection) {
                purgeNode(v, target, uuid, id, depth + 1, seen, budget);
            } else if (isInteresting(v.getClass().getName())) {
                purgeNode(v, target, uuid, id, depth + 1, seen, budget);
            }
        }
    }

    private static void purgeCollection(Collection<?> c, Object target, UUID uuid, int id,
                                        int depth, Set<Object> seen, int[] budget) {
        try { if (uuid != null) c.remove(uuid); } catch (Throwable ignored) {}
        try { c.remove(target); } catch (Throwable ignored) {}
        int size;
        try { size = c.size(); } catch (Throwable t) { return; }
        if (size > 4096 || depth >= MAX_DEPTH) return;
        List<Object> copy = new ArrayList<Object>();
        try { copy.addAll(c); } catch (Throwable ignored) {}
        for (Object v : copy) {
            if (budget[0] <= 0) return;
            if (v == null || v == target) continue;
            if (holdsDirectly(v, target)) {
                try { c.remove(v); } catch (Throwable ignored) {}
                continue;
            }
            if (v instanceof Map || v instanceof Collection) {
                purgeNode(v, target, uuid, id, depth + 1, seen, budget);
            } else if (isInteresting(v.getClass().getName())) {
                purgeNode(v, target, uuid, id, depth + 1, seen, budget);
            }
        }
    }

    private static void purgeMultiMap(Object root, Object target) {
        for (Field f : allFields(root.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(root);
                if (v instanceof Collection) {
                    try { ((Collection<?>) v).remove(target); } catch (Throwable ignored) {}
                } else if (v instanceof Map) {
                    Map<?, ?> map = (Map<?, ?>) v;
                    for (Object val : new ArrayList<Object>(map.values())) {
                        if (val instanceof Collection) {
                            try { ((Collection<?>) val).remove(target); } catch (Throwable ignored) {}
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    private static void purgeSectionStorage(Object storage, Object target, UUID uuid, int id,
                                            int depth, Set<Object> seen, int[] budget) {
        Map<?, ?> sections = null;
        for (Field f : allFields(storage.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(storage);
                if (v instanceof Map) {
                    sections = (Map<?, ?>) v;
                    break;
                }
            } catch (Throwable ignored) {}
        }
        if (sections == null) return;
        Object section = null;
        int[] coords = chunkCoords(target);
        if (coords != null) {
            long key = chunkKey(coords[0], coords[1]);
            section = invokeLongGetter(storage, key);
            if (section == null) {
                try { section = sections.get(Long.valueOf(key)); } catch (Throwable ignored) {}
            }
        }
        if (section == null) {
            int limit = 4096;
            try {
                for (Object v : new ArrayList<Object>(sections.values())) {
                    if (--limit < 0) break;
                    if (v != null && sectionContains(v, target)) {
                        section = v;
                        break;
                    }
                }
            } catch (Throwable ignored) {}
        }
        if (section != null) purgeNode(section, target, uuid, id, depth + 1, seen, budget);
    }

    private static Object invokeLongGetter(Object holder, long key) {
        for (Method m : holder.getClass().getMethods()) {
            if (m.getParameterCount() != 1 || m.getParameterTypes()[0] != long.class) continue;
            String n = m.getName();
            if (!(n.equals("getSection") || n.equals("getExistingSection") || n.startsWith("m_")
                    || n.startsWith("func_"))) continue;
            Class<?> rt = m.getReturnType();
            if (rt == void.class || rt == long.class || rt == int.class || rt == boolean.class) continue;
            try {
                m.setAccessible(true);
                Object r = m.invoke(holder, Long.valueOf(key));
                if (r != null) return r;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static boolean sectionContains(Object section, Object target) {
        for (Field f : allFields(section.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(section);
                if (v instanceof Collection) {
                    try { if (((Collection<?>) v).contains(target)) return true; } catch (Throwable ignored) {}
                } else if (v instanceof Map) {
                    for (Object val : ((Map<?, ?>) v).values()) {
                        if (val instanceof Collection) {
                            try { if (((Collection<?>) val).contains(target)) return true; } catch (Throwable ignored) {}
                        }
                    }
                }
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static boolean holdsDirectly(Object holder, Object target) {
        if (holder == null || holder == target) return false;
        if (holder instanceof Collection) {
            try { return ((Collection<?>) holder).contains(target); } catch (Throwable ignored) {}
        }
        if (holder instanceof Map) {
            try { return ((Map<?, ?>) holder).containsValue(target); } catch (Throwable ignored) {}
        }
        for (Field f : allFields(holder.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(holder);
                if (v == target) return true;
            } catch (Throwable ignored) {}
        }
        return false;
    }

    private static int[] chunkCoords(Object entity) {
        double x = num(entity, "getX", "m_20185_", "func_226277_ct_", "getPosX");
        double z = num(entity, "getZ", "m_20189_", "func_226281_cx_", "getPosZ");
        if (Double.isNaN(x) || Double.isNaN(z)) return null;
        int cx = ((int) Math.floor(x)) >> 4;
        int cz = ((int) Math.floor(z)) >> 4;
        return new int[]{cx, cz};
    }

    private static long chunkKey(int cx, int cz) {
        return (((long) cx) & 4294967295L) | ((((long) cz) & 4294967295L) << 32);
    }

    private static double num(Object o, String... names) {
        for (String n : names) {
            try {
                Method m = o.getClass().getMethod(n);
                Object r = m.invoke(o);
                if (r instanceof Number) return ((Number) r).doubleValue();
            } catch (Throwable ignored) {}
        }
        return Double.NaN;
    }

    private static UUID uuidOf(Object entity) {
        try {
            Object r = entity.getClass().getMethod("getUUID").invoke(entity);
            if (r instanceof UUID) return (UUID) r;
        } catch (Throwable ignored) {}
        try {
            Object r = entity.getClass().getMethod("getUniqueID").invoke(entity);
            if (r instanceof UUID) return (UUID) r;
        } catch (Throwable ignored) {}
        return null;
    }

    private static int idOf(Object entity) {
        for (String n : new String[]{"getId", "getEntityId", "m_19879_"}) {
            try {
                Object r = entity.getClass().getMethod(n).invoke(entity);
                if (r instanceof Number) return ((Number) r).intValue();
            } catch (Throwable ignored) {}
        }
        return -1;
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) list.add(f);
            } catch (Throwable ignored) {}
        }
        return list;
    }
}
