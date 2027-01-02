package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 生命锁：为受保护实体记录权威生命值，外部改写后立即恢复。
 */
public final class LoliHealthLock {

    private LoliHealthLock() {}

    private static final Map<UUID, Float> LOCKED = new ConcurrentHashMap<UUID, Float>();
    private static final int MAX_ENTRIES = 4096;

    public static void lock(UUID id, float health) {
        if (id == null || !Float.isFinite(health) || health <= 0.0F) return;
        if (LOCKED.size() > MAX_ENTRIES) LOCKED.clear();
        LOCKED.put(id, health);
    }

    public static boolean checkAndFix(Object entity) {
        if (entity == null) return false;
        try {
            UUID id = uuid(entity);
            if (id == null) return false;
            Float locked = LOCKED.get(id);
            if (locked == null) return false;
            float health = readFloat(entity, "getHealth");
            if (Float.isFinite(health) && health >= locked) return false;
            invokeSetHealth(entity, locked);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void forget(UUID id) {
        if (id != null) LOCKED.remove(id);
    }

    public static void prune() {
        if (LOCKED.size() > MAX_ENTRIES) LOCKED.clear();
    }

    private static float readFloat(Object obj, String method) {
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(method) && m.getParameterCount() == 0
                        && m.getReturnType() == float.class) {
                    m.setAccessible(true);
                    return ((Number) m.invoke(obj)).floatValue();
                }
            }
        } catch (Throwable ignored) {
        }
        return 0.0F;
    }

    private static void invokeSetHealth(Object entity, float value) {
        try {
            for (Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setHealth") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == float.class) {
                    m.setAccessible(true);
                    m.invoke(entity, Float.valueOf(value));
                    return;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static UUID uuid(Object entity) {
        try {
            for (String n : new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v instanceof UUID) return (UUID) v;
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
