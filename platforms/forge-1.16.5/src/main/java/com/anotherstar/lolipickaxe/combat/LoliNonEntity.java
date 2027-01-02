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
 * 非实体生物（不继承 Minecraft Entity 的自定义生物/首领）通用支持。
 *
 * <p>通过鸭子类型识别：拥有位置、包围盒、移除标志与生命周期方法，而不是按任何模组身份或类名判断。
 * 提供发现、范围/射线命中、服务端清除（同时通知客户端移除）与客户端移除。</p>
 */
public final class LoliNonEntity {

    private LoliNonEntity() {}

    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LoliPickaxe");
    private static volatile long lastEmptyLog;

    private static final long CACHE_TTL_MS = 5000L;
    private static final Map<Object, CacheEntry> CACHE =
            Collections.synchronizedMap(new java.util.WeakHashMap<Object, CacheEntry>());
    private static final Map<Class<?>, Boolean> NON_ENTITY_CACHE =
            new java.util.concurrent.ConcurrentHashMap<Class<?>, Boolean>();

    private static final class CacheEntry {
        final long time;
        final List<Object> managers;
        CacheEntry(long time, List<Object> managers) {
            this.time = time;
            this.managers = managers;
        }
    }

    private static final String[] ENTITY_CLASSES = {
            "net.minecraft.world.entity.Entity", "net.minecraft.entity.Entity"};

    /** 收集世界中所有尚未移除的非实体生物。 */
    public static List<Object> collect(Object level) {
        List<Object> out = new ArrayList<Object>();
        if (level == null) return out;
        List<Object> managers = managers(level);
        for (Object manager : managers) {
            Map<?, ?> map = mapOf(manager);
            if (map == null) continue;
            List<Object> values;
            try {
                values = new ArrayList<Object>(map.values());
            } catch (Throwable t) {
                continue;
            }
            for (Object v : values) {
                if (v == null || isRemoved(v) || !isNonEntity(v)) continue;
                out.add(v);
            }
        }
        if (out.isEmpty() && managers.isEmpty()) {
            long now = System.currentTimeMillis();
            if (now - lastEmptyLog > 30000L) {
                lastEmptyLog = now;
                try { LOG.info("[LoliPickaxe] nonentity manager not found for level " + level.getClass().getName()); } catch (Throwable ignored) {}
            }
        }
        if (out.isEmpty()) {
            // 可能刚刚生成：忽略缓存强制刷新一次。
            CACHE.remove(level);
            for (Object manager : managers(level)) {
                Map<?, ?> map = mapOf(manager);
                if (map == null) continue;
                try {
                    for (Object v : new ArrayList<Object>(map.values())) {
                        if (v == null || isRemoved(v) || !isNonEntity(v)) continue;
                        out.add(v);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
        return out;
    }

    /** 范围内清除，返回命中数量。 */
    public static int killArea(Object level, double minX, double minY, double minZ,
                               double maxX, double maxY, double maxZ) {
        int count = 0;
        for (Object target : collect(level)) {
            double[] b = boxOf(target);
            if (b == null) continue;
            if (b[3] < minX || b[0] > maxX || b[4] < minY || b[1] > maxY
                    || b[5] < minZ || b[2] > maxZ) continue;
            if (kill(level, target)) count++;
        }
        return count;
    }

    /** 视线射线清除，返回命中数量。 */
    public static int killRay(Object level, double ox, double oy, double oz,
                              double dx, double dy, double dz, double range) {
        if (level == null) return 0;
        Object best = null;
        double bestT = range + 1.0D;
        for (Object target : collect(level)) {
            double[] b = boxOf(target);
            if (b == null) continue;
            double t = rayBox(ox, oy, oz, dx, dy, dz, b);
            if (t >= 0.0D && t <= range && t < bestT) {
                bestT = t;
                best = target;
            }
        }
        return best != null && kill(level, best) ? 1 : 0;
    }


    /** 视线射线内是否存在非实体生物（客户端选目标用）。 */
    public static boolean aimed(Object level, double ox, double oy, double oz,
                                double dx, double dy, double dz, double range) {
        if (level == null) return false;
        for (Object target : collect(level)) {
            double[] b = boxOf(target);
            if (b == null) continue;
            double t = rayBox(ox, oy, oz, dx, dy, dz, b);
            if (t >= 0.0D && t <= range) return true;
        }
        return false;
    }

    /** 服务端清除一个非实体生物：标记移除、调用生命周期、从管理器映射移除，并通知客户端。 */
    public static boolean kill(Object level, Object target) {
        if (target == null || isRemoved(target)) return false;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        int id = idOf(target);
        try { invokeOne(target, "setRemoved", boolean.class, Boolean.TRUE); } catch (Throwable ignored) {}
        try { writeRemovedField(target); } catch (Throwable ignored) {}
        try { invokeNoArg(target, "onRemove"); } catch (Throwable ignored) {}
        boolean changed = false;
        if (level != null) {
            for (Object manager : managers(level)) {
                Map<?, ?> map = mapOf(manager);
                if (map == null) continue;
                if (id >= 0) {
                    try { if (map.remove(Integer.valueOf(id)) != null) changed = true; } catch (Throwable ignored) {}
                }
                try { if (map.remove(target) != null) changed = true; } catch (Throwable ignored) {}
                try {
                    Iterator<?> it = map.entrySet().iterator();
                    while (it.hasNext()) {
                        Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
                        if (e.getValue() == target) {
                            it.remove();
                            changed = true;
                        }
                    }
                } catch (Throwable ignored) {}
            }
            // 不强制删除客户端非实体渲染：保留视觉以便观察（只做服务端状态清除）。
            if (false && id >= 0) sendRemoveEffect(level, id);
        }
        try {
            LOG.info("[LoliPickaxe] nonentity cleared: id=" + id + " type=" + target.getClass().getName()
                    + " mapRemoved=" + changed);
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** 直接写 removed 字段，避免对方 setRemoved 内部有额外检查。 */
    private static void writeRemovedField(Object target) {
        for (Class<?> c = target.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                Field f = c.getDeclaredField("removed");
                if (f.getType() == boolean.class) {
                    f.setAccessible(true);
                    f.setBoolean(target, true);
                    return;
                }
            } catch (Throwable ignored) {
            }
        }
    }

    /** 客户端按 id 移除非实体生物（渲染前检查 removed/映射）。 */
    public static boolean clientRemove(Object level, int id) {
        if (level == null) return false;
        boolean removed = false;
        for (Object manager : managers(level)) {
            Map<?, ?> map = mapOf(manager);
            if (map == null) continue;
            Object target = null;
            try { target = map.get(Integer.valueOf(id)); } catch (Throwable ignored) {}
            if (target == null) {
                try {
                    for (Object v : new ArrayList<Object>(map.values())) {
                        if (v != null && idOf(v) == id) { target = v; break; }
                    }
                } catch (Throwable ignored) {}
            }
            if (target == null) continue;
            try { invokeOne(target, "setRemoved", boolean.class, Boolean.TRUE); } catch (Throwable ignored) {}
            try { if (map.remove(Integer.valueOf(id)) != null) removed = true; } catch (Throwable ignored) {}
            try { if (map.remove(target) != null) removed = true; } catch (Throwable ignored) {}
            try {
                Iterator<?> it = map.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
                    if (e.getValue() == target) {
                        it.remove();
                        removed = true;
                    }
                }
            } catch (Throwable ignored) {}
        }
        return removed;
    }

    /* ---------------- 发现管理器 ---------------- */

    private static List<Object> managers(Object level) {
        long now = System.currentTimeMillis();
        CacheEntry ce = CACHE.get(level);
        if (ce != null && now - ce.time < CACHE_TTL_MS) return ce.managers;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        List<Object> found = new ArrayList<Object>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
        Object storage = null;
        for (String n : new String[]{"getDataStorage", "m_8895_", "func_7145_", "getWorldData"}) {
            try {
                Method m = level.getClass().getMethod(n);
                storage = m.invoke(level);
                if (storage != null) break;
            } catch (Throwable ignored) {}
        }
        if (storage != null) scanManagers(storage, found, seen, 0);
        if (found.isEmpty()) {
            for (Field f : allFields(level.getClass())) {
                if (Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    Object v = f.get(level);
                    if (v == null || v == level) continue;
                    if (v instanceof Map) {
                        Map<?, ?> map = (Map<?, ?>) v;
                        if (map.size() <= 4096) {
                            for (Object value : new ArrayList<Object>(map.values())) scanManagers(value, found, seen, 0);
                        }
                    } else {
                        scanManagers(v, found, seen, 0);
                    }
                } catch (Throwable ignored) {}
            }
        }
        if (found.isEmpty()) findStaticManagers(level, found);
        ce = new CacheEntry(now, found);
        CACHE.put(level, ce);
        return found;
    }

    private static void scanManagers(Object root, List<Object> out, Set<Object> seen, int depth) {
        if (root == null || depth > 3 || !seen.add(root)) return;
        if (root instanceof Map) {
            Map<?, ?> map = (Map<?, ?>) root;
            if (map.size() <= 4096) {
                for (Object v : new ArrayList<Object>(map.values())) scanManagers(v, out, seen, depth + 1);
            }
            return;
        }
        if (root instanceof Collection) {
            Collection<?> c = (Collection<?>) root;
            if (c.size() <= 4096) {
                for (Object v : new ArrayList<Object>(c)) scanManagers(v, out, seen, depth + 1);
            }
            return;
        }
        String cn = root.getClass().getName();
        if (cn.startsWith("java.") || cn.startsWith("javax.") || cn.startsWith("jdk.")
                || cn.startsWith("sun.") || cn.startsWith("org.") || cn.startsWith("io.")) return;
        Map<?, ?> map = findNonEntityMap(root);
        if (map != null && !out.contains(root)) out.add(root);
        if (depth >= 2) return;
        boolean interesting = cn.contains("SavedData") || cn.contains("Manager") || cn.contains("Storage")
                || cn.contains("Data") || cn.contains("Level") || cn.contains("World") || cn.contains("Holder");
        if (!interesting) return;
        for (Field f : LoliReflect.allFields(root.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(root);
                if (v == null || v == root || v == out) continue;
                if (v instanceof Map || v instanceof Collection) scanManagers(v, out, seen, depth + 1);
                else {
                    String vn = v.getClass().getName();
                    if (vn.startsWith("net.minecraft.") || vn.startsWith("com.anotherstar.")
                            || vn.contains("Manager") || vn.contains("SavedData")) {
                        scanManagers(v, out, seen, depth + 1);
                    }
                }
            } catch (Throwable ignored) {}
        }
    }

    /** 用 JVMTI/Unsafe 枚举静态 Map<Level, Manager>；限定候选数，避免全类扫描卡顿。 */
    private static void findStaticManagers(Object level, List<Object> out) {
        try {
            Class<?> agent = Class.forName("com.anotherstar.lolipickaxe.arch.LoliDynamicAgent");
            Object instrumentation = agent.getMethod("instrumentation").invoke(null);
            if (instrumentation == null) return;
            Class<?> instType = Class.forName("java.lang.instrument.Instrumentation");
            Object classes = instType.getMethod("getAllLoadedClasses").invoke(instrumentation);
            if (!(classes instanceof Class<?>[])) return;
            Class<?>[] arr = (Class<?>[]) classes;
            int checked = 0;
            for (Class<?> c : arr) {
                if (c == null || ++checked > 4000) break;
                String cn = c.getName();
                // 通用结构特征：只查含 Manager/Data/Saved/Storage 的类，不做无差别反射
                if (!(cn.contains("Manager") || cn.contains("Data") || cn.contains("Saved")
                        || cn.contains("Storage") || cn.contains("Level"))) continue;
                for (Field f : LoliReflect.allFields(c)) {
                    if (!Modifier.isStatic(f.getModifiers())) continue;
                    if (!Map.class.isAssignableFrom(f.getType())) continue;
                    try {
                        f.setAccessible(true);
                        Object value = f.get(null);
                        if (!(value instanceof Map)) continue;
                        Map<?, ?> map = (Map<?, ?>) value;
                        Object manager = map.get(level);
                        if (manager != null && (findNonEntityMap(manager) != null || hasMapField(manager))) {
                            if (!out.contains(manager)) out.add(manager);
                        }
                    } catch (Throwable ignored) {}
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean hasMapField(Object o) {
        if (o == null) return false;
        for (Field f : LoliReflect.allFields(o.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            if (Map.class.isAssignableFrom(f.getType())) return true;
        }
        return false;
    }

    private static Map<?, ?> mapOf(Object manager) {
        Map<?, ?> map = findNonEntityMap(manager);
        if (map != null) return map;
        for (Field f : allFields(manager.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(manager);
                if (v instanceof Map) return (Map<?, ?>) v;
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static Map<?, ?> findNonEntityMap(Object root) {
        if (root == null) return null;
        for (Field f : LoliReflect.allFields(root.getClass())) {
            if (Modifier.isStatic(f.getModifiers())) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(root);
                if (!(v instanceof Map)) continue;
                Map<?, ?> map = (Map<?, ?>) v;
                if (map.isEmpty()) continue;
                for (Object e : map.values()) {
                    if (e != null && isNonEntity(e)) return map;
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    /* ---------------- 鸭子类型 ---------------- */

    public static boolean isNonEntity(Object o) {
        if (o == null) return false;
        Class<?> c = o.getClass();
        Boolean cached = NON_ENTITY_CACHE.get(c);
        if (cached != null) return cached.booleanValue();
        boolean result = false;
        try {
            String cn = c.getName();
            if (!cn.startsWith("java.") && !cn.startsWith("net.minecraft.") && !cn.startsWith("com.mojang.")) {
                boolean entity = false;
                for (String en : ENTITY_CLASSES) {
                    try {
                        Class<?> ec = Class.forName(en);
                        if (ec.isInstance(o)) { entity = true; break; }
                    } catch (Throwable ignored) {}
                }
                result = !entity && hasMethod(c, "getBoundingBox", 0)
                        && hasMethod(c, "setRemoved", 1)
                        && hasMethod(c, "isRemoved", 0)
                        && hasMethod(c, "onRemove", 0)
                        && hasMethod(c, "getPos", 0);
            }
        } catch (Throwable ignored) {
        }
        NON_ENTITY_CACHE.put(c, Boolean.valueOf(result));
        return result;
    }

    private static boolean hasMethod(Class<?> type, String name, int params) {
        for (Method m : type.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == params) return true;
        }
        return false;
    }

    private static boolean isRemoved(Object o) {
        try {
            Object r = invokeNoArg(o, "isRemoved", "m_213877_");
            if (r instanceof Boolean) return ((Boolean) r).booleanValue();
        } catch (Throwable ignored) {}
        try {
            for (Field f : LoliReflect.allFields(o.getClass())) {
                if (f.getType() != boolean.class) continue;
                if (!f.getName().equals("removed")) continue;
                f.setAccessible(true);
                return f.getBoolean(o);
            }
        } catch (Throwable ignored) {}
        return false;
    }

    private static int idOf(Object o) {
        try {
            Object r = invokeNoArg(o, "getId", "getEntityId", "m_19879_");
            if (r instanceof Number) return ((Number) r).intValue();
        } catch (Throwable ignored) {}
        return -1;
    }

    /* ---------------- 位置/包围盒 ---------------- */

    private static double[] boxOf(Object o) {
        try {
            Method m = o.getClass().getMethod("getBoundingBox");
            Object b = m.invoke(o);
            if (b != null) {
                double[] r = new double[6];
                if (readBox(b, r)) return r;
            }
        } catch (Throwable ignored) {}
        double[] pos = posOf(o);
        if (pos == null) return null;
        double w = num(o, "getWidth", "getBbWidth", "m_20205_");
        if (Double.isNaN(w) || w <= 0.0D) w = 1.0D;
        double h = num(o, "getHeight", "getBbHeight", "m_20206_");
        if (Double.isNaN(h) || h <= 0.0D) h = 1.0D;
        return new double[]{pos[0] - w / 2.0D, pos[1], pos[2] - w / 2.0D,
                pos[0] + w / 2.0D, pos[1] + h, pos[2] + w / 2.0D};
    }

    private static double[] posOf(Object o) {
        try {
            Object pos = invokeNoArg(o, "getPos", "m_20182_", "func_213303_ch");
            double[] r = new double[3];
            if (pos != null && readVec(pos, r)) return r;
        } catch (Throwable ignored) {}
        return null;
    }

    private static boolean readVec(Object vec, double[] out) {
        try {
            out[0] = fieldDouble(vec, "x", "f_82479_", "field_72450_a");
            out[1] = fieldDouble(vec, "y", "f_82480_", "field_72448_b");
            out[2] = fieldDouble(vec, "z", "f_82481_", "field_72449_c");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean readBox(Object box, double[] out) {
        try {
            out[0] = fieldDouble(box, "minX", "f_82288_", "field_72340_a");
            out[1] = fieldDouble(box, "minY", "f_82289_", "field_72338_b");
            out[2] = fieldDouble(box, "minZ", "f_82290_", "field_72339_c");
            out[3] = fieldDouble(box, "maxX", "f_82291_", "field_72336_d");
            out[4] = fieldDouble(box, "maxY", "f_82292_", "field_72337_e");
            out[5] = fieldDouble(box, "maxZ", "f_82293_", "field_72334_f");
            return true;
        } catch (Throwable ignored) {
        }
        try {
            int i = 0;
            for (Class<?> c = box.getClass(); c != null && c != Object.class && i < 6; c = c.getSuperclass()) {
                for (Field f : LoliReflect.allFields(c)) {
                    if (Modifier.isStatic(f.getModifiers())) continue;
                    if (f.getType() != double.class) continue;
                    f.setAccessible(true);
                    out[i++] = f.getDouble(box);
                }
            }
            return i >= 6;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static double fieldDouble(Object o, String... names) {
        for (String n : names) {
            for (Class<?> c = o.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                try {
                    Field f = c.getDeclaredField(n);
                    f.setAccessible(true);
                    return f.getDouble(o);
                } catch (Throwable ignored) {}
            }
        }
        throw new IllegalStateException("field not found");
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

    private static double rayBox(double ox, double oy, double oz, double dx, double dy, double dz, double[] b) {
        double tmin = 0.0D;
        double tmax = Double.MAX_VALUE;
        double[] o = {ox, oy, oz};
        double[] d = {dx, dy, dz};
        for (int i = 0; i < 3; i++) {
            double min = b[i];
            double max = b[i + 3];
            if (Math.abs(d[i]) < 1.0E-9D) {
                if (o[i] < min || o[i] > max) return -1.0D;
                continue;
            }
            double t1 = (min - o[i]) / d[i];
            double t2 = (max - o[i]) / d[i];
            if (t1 > t2) {
                double tmp = t1;
                t1 = t2;
                t2 = tmp;
            }
            if (t1 > tmin) tmin = t1;
            if (t2 < tmax) tmax = t2;
            if (tmin > tmax) return -1.0D;
        }
        return tmin;
    }

    /* ---------------- 反射工具 ---------------- */

    private static Object invokeNoArg(Object target, String... names) {
        for (String n : names) {
            try {
                Method m = target.getClass().getMethod(n);
                m.setAccessible(true);
                return m.invoke(target);
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static void invokeOne(Object target, String name, Class<?> param, Object arg) {
        for (Method m : target.getClass().getMethods()) {
            if (!m.getName().equals(name) || m.getParameterCount() != 1) continue;
            if (param != null && !m.getParameterTypes()[0].isAssignableFrom(param)) continue;
            try {
                m.setAccessible(true);
                m.invoke(target, arg);
                return;
            } catch (Throwable ignored) {}
        }
    }

    private static void sendRemoveEffect(Object level, int id) {
        try {
            Object server = invokeNoArg(level, "getServer", "m_7654_");
            if (server == null) return;
            Object playerList = invokeNoArg(server, "getPlayerList", "m_6846_");
            if (playerList == null) return;
            Object players = invokeNoArg(playerList, "getPlayers", "m_11314_");
            if (!(players instanceof Collection)) return;
            Class<?> network = Class.forName("com.anotherstar.lolipickaxe.network.ModNetwork");
            Method send = null;
            for (Method m : network.getMethods()) {
                if (m.getName().equals("sendClientEffect") && m.getParameterCount() == 3) {
                    send = m;
                    break;
                }
            }
            if (send == null) return;
            send.setAccessible(true);
            for (Object p : (Collection<?>) players) {
                try { send.invoke(null, p, Integer.valueOf(4), Integer.valueOf(id)); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
    }

    private static List<Field> allFields(Class<?> type) {
        List<Field> list = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                for (Field f : LoliReflect.allFields(c)) list.add(f);
            } catch (Throwable ignored) {}
        }
        return list;
    }
}
