package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 幽灵清除：扫描已加载类的静态容器，移除对已判死实体的引用；
 * 并尝试从事件总线注销该实体。
 *
 * <p>依据的是「已判死的 UUID/实例」这一通用条件，不识别任何模组身份。</p>
 */
public final class LoliGhostPurge {

    private LoliGhostPurge() {}

    private static final int MAX_CLASSES = 1500;
    private static final int MAX_FIELDS = 4;
    private static final long COOLDOWN_MS = 1000L;
    private static volatile long lastSweep;

    /** 对已判死实体做一次幽灵清除。 */
    public static void sweep(Object deadEntity, UUID deadUuid) {
        if (deadEntity == null && deadUuid == null) return;
        long now = System.currentTimeMillis();
        if (now - lastSweep < COOLDOWN_MS) return;
        lastSweep = now;
        try {
            LoliEventBusGuard.unregister(deadEntity);
        } catch (Throwable ignored) {
        }
        Class<?>[] classes = loadedClasses();
        if (classes == null) return;
        int budget = MAX_CLASSES;
        for (Class<?> type : classes) {
            if (type == null || --budget < 0) break;
            try {
                String cn = type.getName();
                if (cn.startsWith("java.") || cn.startsWith("javax.") || cn.startsWith("sun.")
                        || cn.startsWith("jdk.") || cn.startsWith("com.sun.")
                        || cn.startsWith("io.netty.") || cn.startsWith("org.lwjgl.")
                        || cn.startsWith("it.unimi.")) continue;
                Field[] fields;
                try {
                    fields = type.getDeclaredFields();
                } catch (Throwable t) {
                    continue;
                }
                int fieldBudget = MAX_FIELDS;
                for (Field f : fields) {
                    if (--fieldBudget < 0) break;
                    if (!Modifier.isStatic(f.getModifiers())) continue;
                    Class<?> ft = f.getType();
                    if (!Map.class.isAssignableFrom(ft) && !Collection.class.isAssignableFrom(ft)
                            && !ft.isArray()) continue;
                    try {
                        f.setAccessible(true);
                        Object value = f.get(null);
                        if (value != null) clean(value, deadEntity, deadUuid);
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
    }

    private static void clean(Object container, Object target, UUID uuid) {
        try {
            if (container instanceof Map) {
                Map<?, ?> map = (Map<?, ?>) container;
                if (map.size() > 512) {
                    try {
                        if (target != null) map.remove(target);
                        if (uuid != null) map.remove(uuid);
                    } catch (Throwable ignored) {}
                    return;
                }
                Iterator<?> it = map.entrySet().iterator();
                while (it.hasNext()) {
                    Map.Entry<?, ?> e = (Map.Entry<?, ?>) it.next();
                    if (matches(e.getValue(), target, uuid) || matches(e.getKey(), target, uuid)) {
                        it.remove();
                    }
                }
            } else if (container instanceof Collection) {
                Collection<?> col = (Collection<?>) container;
                if (col.size() > 512) {
                    try { if (target != null) col.remove(target); } catch (Throwable ignored) {}
                    return;
                }
                Iterator<?> it = col.iterator();
                while (it.hasNext()) {
                    if (matches(it.next(), target, uuid)) it.remove();
                }
            } else if (container.getClass().isArray() && container.getClass().getComponentType() == Object.class) {
                Object[] arr = (Object[]) container;
                for (int i = 0; i < arr.length; i++) {
                    if (matches(arr[i], target, uuid)) arr[i] = null;
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean matches(Object value, Object target, UUID uuid) {
        if (value == null) return false;
        if (value == target) return true;
        if (uuid != null && uuid.equals(value)) return true;
        return false;
    }

    private static Class<?>[] loadedClasses() {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.arch.LoliDynamicAgent");
            Object instrumentation = c.getMethod("instrumentation").invoke(null);
            if (instrumentation == null) return null;
            return (Class<?>[]) instrumentation.getClass().getMethod("getAllLoadedClasses").invoke(instrumentation);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
