package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 字段回溯：为受保护玩家记录关键字段快照，若被外部改坏就恢复。
 *
 * <p>依据的是「这些字段应当是什么值」这一白名单式状态防御，不识别任何模组身份。</p>
 */
public final class LoliFieldBacktrack {

    private LoliFieldBacktrack() {}

    private static final class Snapshot {
        float health;
        float maxHealth;
        int deathTime;
        int hurtTime;
        int invulnerableTime;
        boolean removed;
        Object removalReason;
        double x, y, z;
        double mx, my, mz;
        Object levelCallback;
    }

    private static final Map<UUID, Snapshot> SNAPSHOTS = new ConcurrentHashMap<UUID, Snapshot>();
    private static final int MAX_ENTRIES = 4096;

    /** 记录快照。 */
    public static void snapshot(Object entity) {
        if (entity == null) return;
        try {
            UUID id = uuid(entity);
            if (id == null) return;
            if (SNAPSHOTS.size() > MAX_ENTRIES) SNAPSHOTS.clear();
            Snapshot s = new Snapshot();
            s.health = readFloat(entity, "getHealth");
            s.maxHealth = readFloat(entity, "getMaxHealth");
            s.deathTime = readIntField(entity, "deathTime");
            s.hurtTime = readIntField(entity, "hurtTime");
            s.invulnerableTime = readIntField(entity, "invulnerableTime");
            s.removed = readBooleanField(entity, "removed");
            s.removalReason = readField(entity, "removalReason");
            s.x = readDoubleField(entity, "x");
            s.y = readDoubleField(entity, "y");
            s.z = readDoubleField(entity, "z");
            s.levelCallback = readField(entity, "levelCallback");
            SNAPSHOTS.put(id, s);
        } catch (Throwable ignored) {
        }
    }

    /** 恢复快照。 */
    public static void restore(Object entity) {
        if (entity == null) return;
        try {
            UUID id = uuid(entity);
            if (id == null) return;
            Snapshot s = SNAPSHOTS.get(id);
            if (s == null) return;
            // 血量
            if (s.health > 0.0F) {
                try {
                    Method setHealth = findMethod(entity.getClass(), "setHealth", float.class);
                    if (setHealth != null) {
                        setHealth.setAccessible(true);
                        setHealth.invoke(entity, Float.valueOf(s.health));
                    }
                } catch (Throwable ignored) {
                }
            }
            // 死亡字段
            writeIntField(entity, "deathTime", s.deathTime);
            writeIntField(entity, "hurtTime", s.hurtTime);
            writeIntField(entity, "invulnerableTime", s.invulnerableTime);
            writeBooleanField(entity, "removed", s.removed);
            writeField(entity, "removalReason", s.removalReason);
            writeDoubleField(entity, "x", s.x);
            writeDoubleField(entity, "y", s.y);
            writeDoubleField(entity, "z", s.z);
            writeField(entity, "levelCallback", s.levelCallback);
        } catch (Throwable ignored) {
        }
    }

    public static void prune() {
        if (SNAPSHOTS.size() > MAX_ENTRIES) SNAPSHOTS.clear();
    }

    public static void forget(UUID id) {
        if (id != null) SNAPSHOTS.remove(id);
    }

    /* ---------------- 反射工具 ---------------- */

    private static UUID uuid(Object entity) {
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

    private static float readFloat(Object obj, String method) {
        try {
            Method m = findMethod(obj.getClass(), method);
            if (m != null) return ((Number) m.invoke(obj)).floatValue();
        } catch (Throwable ignored) {}
        return 0.0F;
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredMethod(name, params); } catch (Throwable ignored) {}
        }
        return null;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
        return null;
    }

    private static int readIntField(Object obj, String name) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == int.class) { f.setAccessible(true); return f.getInt(obj); }
        } catch (Throwable ignored) {}
        return 0;
    }

    private static boolean readBooleanField(Object obj, String name) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == boolean.class) { f.setAccessible(true); return f.getBoolean(obj); }
        } catch (Throwable ignored) {}
        return false;
    }

    private static double readDoubleField(Object obj, String name) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == double.class) { f.setAccessible(true); return f.getDouble(obj); }
        } catch (Throwable ignored) {}
        return 0.0;
    }

    private static Object readField(Object obj, String name) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null) { f.setAccessible(true); return f.get(obj); }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void writeIntField(Object obj, String name, int value) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == int.class) { f.setAccessible(true); f.setInt(obj, value); }
        } catch (Throwable ignored) {}
    }

    private static void writeBooleanField(Object obj, String name, boolean value) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == boolean.class) { f.setAccessible(true); f.setBoolean(obj, value); }
        } catch (Throwable ignored) {}
    }

    private static void writeDoubleField(Object obj, String name, double value) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == double.class) { f.setAccessible(true); f.setDouble(obj, value); }
        } catch (Throwable ignored) {}
    }

    private static void writeField(Object obj, String name, Object value) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null) { f.setAccessible(true); f.set(obj, value); }
        } catch (Throwable ignored) {}
    }
}
