package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实体索引定向清除：只按引擎通用容器类型做 O(1) 定位与移除，
 * 不遍历世界对象图、不按模组身份判断。
 *
 * <p>覆盖：EntityLookup（id 表 + UUID 表）、EntitySectionStorage（按区块 section）、
 * ClassInstanceMultiMap（section 内列表）、EntityTickList、ChunkMap 追踪表、
 * PersistentEntitySectionManager 的已知 UUID 集合，以及世界顶层的实体集合/映射。</p>
 */
public final class LoliEntityIndex {

    private LoliEntityIndex() {}

    private static final Map<Class<?>, Field[]> FIELDS = new ConcurrentHashMap<Class<?>, Field[]>();

    public static void purge(Object level, Object entity) {
        if (level == null || entity == null) return;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        try {
            UUID uuid = uuidOf(entity);
            int id = idOf(entity);
            com.anotherstar.lolipickaxe.combat.LoliLog.log("indexPurge",
                    "class=" + entity.getClass().getName() + " id=" + id, 200L);
            java.util.Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
            purgeLevel(level, entity, uuid, id, seen);
        } catch (Throwable ignored) {
        }
    }

    private static void purgeLevel(Object level, Object target, UUID uuid, int id, java.util.Set<Object> seen) {
        for (Field f : fields(level.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            Object v = get(f, level);
            if (v == null || v == target || v == level) continue;
            purgeHolder(v, target, uuid, id, seen);
        }
    }

    private static void purgeHolder(Object holder, Object target, UUID uuid, int id, java.util.Set<Object> seen) {
        if (holder == null || holder == target) return;
        if (!seen.add(holder)) return;
        String cn = holder.getClass().getName();
        if (holder instanceof Map) {
            removeFromMap((Map<?, ?>) holder, target, uuid, id);
            return;
        }
        if (holder instanceof Collection) {
            removeFromCollection((Collection<?>) holder, target, uuid, id);
            return;
        }
        if (cn.contains("ClassInstanceMultiMap")) {
            purgeMultiMap(holder, target);
            return;
        }
        if (cn.contains("EntityLookup")) {
            for (Field f : fields(holder.getClass())) {
                Object v = get(f, holder);
                if (v instanceof Map) removeFromMap((Map<?, ?>) v, target, uuid, id);
            }
            return;
        }
        if (cn.contains("EntitySectionStorage")) {
            purgeSectionStorage(holder, target, id);
            return;
        }
        if (cn.contains("EntityTickList")) {
            for (Field f : fields(holder.getClass())) {
                Object v = get(f, holder);
                if (v instanceof Map) removeFromMap((Map<?, ?>) v, target, uuid, id);
            }
            return;
        }
        if (cn.contains("PersistentEntitySectionManager") || cn.contains("TransientEntitySectionManager")) {
            for (Field f : fields(holder.getClass())) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Object v = get(f, holder);
                if (v == null || v == target || v == holder) continue;
                if (v instanceof Collection) {
                    removeFromCollection((Collection<?>) v, target, uuid, id);
                } else if (v instanceof Map) {
                    removeFromMap((Map<?, ?>) v, target, uuid, id);
                } else {
                    String vn = v.getClass().getName();
                    if (vn.contains("EntityLookup") || vn.contains("EntitySectionStorage")) {
                        purgeHolder(v, target, uuid, id, seen);
                    }
                }
            }
            return;
        }
        if (cn.contains("ServerChunkCache")) {
            for (Field f : fields(holder.getClass())) {
                Object v = get(f, holder);
                if (v != null && isChunkMap(v.getClass().getName())) purgeHolder(v, target, uuid, id, seen);
            }
            return;
        }
        if (isChunkMap(cn)) {
            for (Field f : fields(holder.getClass())) {
                Object v = get(f, holder);
                if (v instanceof Map) removeFromMap((Map<?, ?>) v, target, uuid, id);
            }
        }
    }

    /** 真正的 ChunkMap 本体，排除内部类（如 DistanceManager）避免引用成环递归。 */
    private static boolean isChunkMap(String cn) {
        return cn.endsWith(".ChunkMap") || "net.minecraft.server.level.ChunkMap".equals(cn);
    }

    private static void removeFromMap(Map<?, ?> map, Object target, UUID uuid, int id) {
        try { if (id >= 0) map.remove(Integer.valueOf(id)); } catch (Throwable ignored) {}
        try { if (uuid != null) map.remove(uuid); } catch (Throwable ignored) {}
        try { map.remove(target); } catch (Throwable ignored) {}
        int size;
        try { size = map.size(); } catch (Throwable t) { return; }
        if (size > 1024) return;
        try {
            Iterator<?> it = map.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
                Object v = e.getValue();
                if (v == target || holdsDirectly(v, target)) it.remove();
            }
        } catch (Throwable ignored) {
        }
    }

    private static void removeFromCollection(Collection<?> c, Object target, UUID uuid, int id) {
        try { if (uuid != null) c.remove(uuid); } catch (Throwable ignored) {}
        try { c.remove(target); } catch (Throwable ignored) {}
        try { if (id >= 0) c.remove(Integer.valueOf(id)); } catch (Throwable ignored) {}
    }

    private static void purgeMultiMap(Object root, Object target) {
        for (Field f : fields(root.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            Object v = get(f, root);
            if (v instanceof Collection) {
                try { ((Collection<?>) v).remove(target); } catch (Throwable ignored) {}
            } else if (v instanceof Map) {
                try {
                    for (Object val : new ArrayList<Object>(((Map<?, ?>) v).values())) {
                        if (val instanceof Collection) {
                            try { ((Collection<?>) val).remove(target); } catch (Throwable ignored) {}
                        }
                    }
                } catch (Throwable ignored) {}
            }
        }
    }

    private static void purgeSectionStorage(Object storage, Object target, int id) {
        Map<?, ?> sections = null;
        for (Field f : fields(storage.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            Object v = get(f, storage);
            if (v instanceof Map) {
                sections = (Map<?, ?>) v;
                break;
            }
        }
        if (sections == null) return;
        Object section = null;
        int[] coords = chunkCoords(target);
        if (coords != null) {
            long key = chunkKey(coords[0], coords[1]);
            try { section = sections.get(Long.valueOf(key)); } catch (Throwable ignored) {}
            if (section == null) section = lookupLong(sections, key);
        }
        if (section == null) {
            int limit = 1024;
            try {
                for (Object v : new ArrayList<Object>(sections.values())) {
                    if (--limit < 0) break;
                    if (v != null && sectionContains(v, target)) { section = v; break; }
                }
            } catch (Throwable ignored) {}
        }
        if (section != null) {
            for (Field f : fields(section.getClass())) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                Object v = get(f, section);
                if (v != null && v.getClass().getName().contains("ClassInstanceMultiMap")) {
                    purgeMultiMap(v, target);
                }
            }
        }
    }

    private static Object lookupLong(Map<?, ?> map, long key) {
        try {
            Method m = map.getClass().getMethod("get", long.class);
            m.setAccessible(true);
            return m.invoke(map, Long.valueOf(key));
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean sectionContains(Object section, Object target) {
        for (Field f : fields(section.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            Object v = get(f, section);
            if (v instanceof Collection) {
                try { if (((Collection<?>) v).contains(target)) return true; } catch (Throwable ignored) {}
            } else if (v instanceof Map) {
                try {
                    for (Object val : ((Map<?, ?>) v).values()) {
                        if (val instanceof Collection) {
                            try { if (((Collection<?>) val).contains(target)) return true; } catch (Throwable ignored) {}
                        }
                    }
                } catch (Throwable ignored) {}
            }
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
        String cn = holder.getClass().getName();
        if (!(cn.startsWith("net.minecraft.") || cn.startsWith("com.anotherstar.")
                || cn.startsWith("com.mojang.") || cn.startsWith("flashfur.")
                || cn.startsWith("it.unimi.dsi."))) return false;
        for (Field f : fields(holder.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (f.getType().isPrimitive()) continue;
            Object v = get(f, holder);
            if (v == target) return true;
        }
        return false;
    }

    private static int[] chunkCoords(Object entity) {
        double x = num(entity, "getX", "m_20185_", "func_226277_ct_", "getPosX");
        double z = num(entity, "getZ", "m_20189_", "func_226281_cx_", "getPosZ");
        if (Double.isNaN(x) || Double.isNaN(z)) return null;
        return new int[]{((int) Math.floor(x)) >> 4, ((int) Math.floor(z)) >> 4};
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
        for (String n : new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"}) {
            try {
                Object r = entity.getClass().getMethod(n).invoke(entity);
                if (r instanceof UUID) return (UUID) r;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static int idOf(Object entity) {
        for (String n : new String[]{"getId", "getEntityId", "m_19879_", "func_145782_y"}) {
            try {
                Object r = entity.getClass().getMethod(n).invoke(entity);
                if (r instanceof Number) return ((Number) r).intValue();
            } catch (Throwable ignored) {}
        }
        return -1;
    }

    private static Field[] fields(Class<?> type) {
        Field[] cached = FIELDS.get(type);
        if (cached != null) return cached;
        java.util.List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : c.getDeclaredFields()) list.add(f);
            } catch (Throwable ignored) {}
        }
        cached = list.toArray(new Field[0]);
        FIELDS.put(type, cached);
        return cached;
    }

    private static Object get(Field f, Object owner) {
        try {
            f.setAccessible(true);
            return f.get(owner);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
