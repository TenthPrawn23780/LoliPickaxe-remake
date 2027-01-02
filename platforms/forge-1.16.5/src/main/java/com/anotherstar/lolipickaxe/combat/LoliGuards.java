package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Guard 对象集合：缴械守卫、属性守卫、速度守卫。
 *
 * <p>全部按「白名单式状态应当是什么值」来修复，不识别任何模组身份。</p>
 */
public final class LoliGuards {

    private LoliGuards() {}

    private static final int MAX_ENTRIES = 4096;

    /* ---------------- 缴械守卫 ---------------- */

    private static final Map<UUID, List<Object>> INVENTORY_SNAPSHOT = new ConcurrentHashMap<UUID, List<Object>>();

    /** 记录玩家背包快照（复制物品栈）。 */
    public static void snapshotInventory(Object player) {
        if (player == null) return;
        try {
            UUID id = uuid(player);
            if (id == null) return;
            Object inv = invokeNoArg(player, "getInventory");
            if (inv == null) return;
            List<Object> items = new ArrayList<Object>();
            Object all = invokeNoArg(inv, "getItems");
            if (all instanceof Iterable) {
                for (Object stack : (Iterable<?>) all) {
                    if (stack == null) continue;
                    if (isEmpty(stack)) continue;
                    Object copy = invokeNoArg(stack, "copy");
                    items.add(copy != null ? copy : stack);
                }
            }
            if (INVENTORY_SNAPSHOT.size() > MAX_ENTRIES) INVENTORY_SNAPSHOT.clear();
            INVENTORY_SNAPSHOT.put(id, items);
        } catch (Throwable ignored) {
        }
    }

    /** 缴械守卫：若背包被整体清空（外部 clearContent 等），从快照恢复。 */
    public static void guardInventory(Object player) {
        if (player == null) return;
        try {
            UUID id = uuid(player);
            if (id == null) return;
            List<Object> snapshot = INVENTORY_SNAPSHOT.get(id);
            if (snapshot == null || snapshot.isEmpty()) return;
            Object inv = invokeNoArg(player, "getInventory");
            if (inv == null) return;
            Object all = invokeNoArg(inv, "getItems");
            if (!(all instanceof Iterable)) return;
            int current = 0;
            for (Object stack : (Iterable<?>) all) {
                if (stack != null && !isEmpty(stack)) current++;
            }
            if (current > 0) return; // 只处理被整体清空的情况，避免干扰正常丢弃
            for (Object stack : snapshot) {
                try {
                    invokeOne(inv, "add", stack);
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
    }

    /* ---------------- 属性守卫 ---------------- */

    private static final Map<UUID, Float> MAX_HEALTH_LOCK = new ConcurrentHashMap<UUID, Float>();

    /** 属性守卫：最大生命属性被外部压低时恢复基值。 */
    public static void guardAttribute(Object entity) {
        if (entity == null) return;
        try {
            UUID id = uuid(entity);
            if (id == null) return;
            float max = readFloat(entity, "getMaxHealth", 20.0F);
            Float locked = MAX_HEALTH_LOCK.get(id);
            if (locked == null) {
                if (MAX_HEALTH_LOCK.size() > MAX_ENTRIES) MAX_HEALTH_LOCK.clear();
                MAX_HEALTH_LOCK.put(id, max);
                return;
            }
            if (max + 1e-3F < locked) {
                // 尝试恢复属性基值
                Object attr = maxHealthAttribute(entity);
                if (attr != null) {
                    Object instance = invokeOneArg(entity, "getAttribute", attr);
                    if (instance != null) {
                        try {
                            Method setBase = findMethod(instance.getClass(), "setBaseValue", float.class);
                            if (setBase != null) {
                                setBase.setAccessible(true);
                                setBase.invoke(instance, Float.valueOf(locked));
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }
                // 兜底：把当前血量补到锁定值
                float health = readFloat(entity, "getHealth", 0.0F);
                if (health < locked) {
                    invokeSetHealth(entity, locked);
                }
            } else if (max > locked) {
                MAX_HEALTH_LOCK.put(id, max);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void forget(UUID id) {
        if (id == null) return;
        INVENTORY_SNAPSHOT.remove(id);
        MAX_HEALTH_LOCK.remove(id);
    }

    public static void prune() {
        if (INVENTORY_SNAPSHOT.size() > MAX_ENTRIES) INVENTORY_SNAPSHOT.clear();
        if (MAX_HEALTH_LOCK.size() > MAX_ENTRIES) MAX_HEALTH_LOCK.clear();
    }

    /* ---------------- 反射工具 ---------------- */

    private static Object maxHealthAttribute(Object entity) {
        try {
            for (String cn : new String[]{"net.minecraft.world.entity.ai.attributes.Attributes",
                    "net.minecraft.entity.ai.attributes.Attributes"}) {
                Class<?> c;
                try {
                    c = Class.forName(cn);
                } catch (Throwable ignored) {
                    continue;
                }
                Field f = findField(c, "MAX_HEALTH");
                if (f == null) continue;
                f.setAccessible(true);
                Object v = f.get(null);
                if (v == null) continue;
                // RegistryObject / Holder 解包
                try {
                    Object got = invokeNoArg(v, "get");
                    if (got != null) return got;
                } catch (Throwable ignored) {
                }
                return v;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static boolean isEmpty(Object stack) {
        try {
            Object v = invokeNoArg(stack, "isEmpty");
            return Boolean.TRUE.equals(v);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void invokeSetHealth(Object entity, float value) {
        try {
            Method m = findMethod(entity.getClass(), "setHealth", float.class);
            if (m != null) {
                m.setAccessible(true);
                m.invoke(entity, Float.valueOf(value));
            }
        } catch (Throwable ignored) {
        }
    }

    private static Method findMethod(Class<?> type, String name, Class<?>... params) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredMethod(name, params);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static float readFloat(Object obj, String method, float def) {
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
        return def;
    }

    private static Object invokeNoArg(Object obj, String name) {
        if (obj == null) return null;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 0) {
                    m.setAccessible(true);
                    return m.invoke(obj);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Object invokeOneArg(Object obj, String name, Object arg) {
        if (obj == null) return null;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1
                        && m.getParameterTypes()[0].isAssignableFrom(arg.getClass())) {
                    m.setAccessible(true);
                    return m.invoke(obj, arg);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void invokeOne(Object obj, String name, Object arg) {
        if (obj == null) return;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    m.invoke(obj, arg);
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
