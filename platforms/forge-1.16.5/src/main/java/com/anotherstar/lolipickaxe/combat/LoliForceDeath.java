package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 强制死亡循环：对已判死的目标每 tick 重试终态写入，直到它真的消失。
 *
 * <p>如果对方把移除/死亡拦下来，下一次 tick 会继续重试；
 * 超过窗口（默认 200 tick）后放弃，避免无限占用。</p>
 */
public final class LoliForceDeath {

    private LoliForceDeath() {}

    private static final long WINDOW_TICKS = 200L;
    private static final int MAX_TARGETS = 2048;

    private static final class Task {
        final Object entity;
        final long deadline;
        Task(Object entity, long deadline) { this.entity = entity; this.deadline = deadline; }
    }

    private static final Map<UUID, Task> TASKS = new ConcurrentHashMap<UUID, Task>();

    /** 登记一个需要持续强制死亡的目标。 */
    public static void schedule(Object entity, long gameTime) {
        if (entity == null) return;
        if (TASKS.size() >= MAX_TARGETS) {
            java.util.Iterator<java.util.Map.Entry<UUID, Task>> it = TASKS.entrySet().iterator();
            if (it.hasNext()) { it.next(); it.remove(); }
        }
        UUID id = uuid(entity);
        if (id == null) return;
        TASKS.put(id, new Task(entity, gameTime + WINDOW_TICKS));
    }

    /** 每 tick 推进。 */
    public static void tick(long gameTime) {
        if (TASKS.isEmpty()) return;
        for (Map.Entry<UUID, Task> entry : new java.util.ArrayList<Map.Entry<UUID, Task>>(TASKS.entrySet())) {
            Task task = entry.getValue();
            if (gameTime > task.deadline) {
                TASKS.remove(entry.getKey());
                continue;
            }
            Object entity = task.entity;
            if (entity == null) {
                TASKS.remove(entry.getKey());
                continue;
            }
            try {
                // 已彻底移除则结束
                if (isRemoved(entity) && !isInWorld(entity)) {
                    TASKS.remove(entry.getKey());
                    continue;
                }
                // 写入终态字段
                writeBoolean(entity, "dead", true);
                writeBoolean(entity, "removed", true);
                writeInt(entity, "deathTime", 20);
                writeFloat(entity, "health", 0.0F);
                // 反射调用 die / setHealth
                invoke(entity, "die", null);
                invoke(entity, "setHealth", Float.valueOf(0.0F));
                // 尝试移除
                try {
                    invoke(entity, "remove", removalReason(entity, "KILLED"));
                } catch (Throwable ignored) {
                }
                try {
                    invoke(entity, "discard");
                } catch (Throwable ignored) {
                }
            } catch (Throwable ignored) {
            }
        }
    }

    public static boolean isPending(UUID id) {
        return id != null && TASKS.containsKey(id);
    }

    public static void prune(long gameTime) {
        if (TASKS.size() <= MAX_TARGETS) return;
        java.util.Iterator<java.util.Map.Entry<UUID, Task>> it = TASKS.entrySet().iterator();
        while (it.hasNext() && TASKS.size() > MAX_TARGETS) { it.next(); it.remove(); }
    }

    /* ---------------- 反射工具 ---------------- */

    private static boolean isRemoved(Object entity) {
        try {
            Object v = invoke(entity, "isRemoved");
            if (v instanceof Boolean) return (Boolean) v;
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isInWorld(Object entity) {
        try {
            Object level = invoke(entity, "level");
            if (level == null) level = invoke(entity, "getLevel");
            if (level == null) return false;
            Object found = null;
            for (Method m : level.getClass().getMethods()) {
                if (m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class) {
                    if (m.getName().equals("getEntity") || m.getName().startsWith("m_")) {
                        found = m.invoke(level, Integer.valueOf(readId(entity)));
                        break;
                    }
                }
            }
            return found != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object invoke(Object target, String name, Object... args) {
        if (target == null) return null;
        for (String candidate : aliases(name)) {
            try {
                for (Method m : target.getClass().getMethods()) {
                    if (!m.getName().equals(candidate)) continue;
                    if (m.getParameterCount() != args.length) continue;
                    m.setAccessible(true);
                    return m.invoke(target, args);
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static String[] aliases(String name) {
        if ("die".equals(name)) return new String[]{"die", "m_6667_", "func_70645_a", "onDeath"};
        if ("setHealth".equals(name)) return new String[]{"setHealth", "m_21153_", "func_70606_j"};
        if ("remove".equals(name)) return new String[]{"remove", "m_142687_", "func_70106_y"};
        if ("discard".equals(name)) return new String[]{"discard", "m_142687_", "func_70106_y"};
        if ("isRemoved".equals(name)) return new String[]{"isRemoved", "m_213877_", "removed"};
        if ("level".equals(name)) return new String[]{"level", "m_9236_", "getLevel", "world"};
        if ("getId".equals(name)) return new String[]{"getId", "getEntityId", "m_19879_", "func_145782_y"};
        if ("getUUID".equals(name)) return new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"};
        return new String[]{name};
    }

    private static Object removalReason(Object entity, String name) {
        try {
            Object level = invoke(entity, "level");
            if (level == null) return null;
            for (Class<?> c : entity.getClass().getClasses()) {
                if (c.isEnum() && c.getSimpleName().equals("RemovalReason")) {
                    for (Object constant : c.getEnumConstants()) {
                        if (((Enum<?>) constant).name().equals(name)) return constant;
                    }
                }
            }
            Class<?> c = Class.forName("net.minecraft.world.entity.Entity$RemovalReason");
            for (Object constant : c.getEnumConstants()) {
                if (((Enum<?>) constant).name().equals(name)) return constant;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static void writeBoolean(Object target, String name, boolean value) {
        try {
            Field f = findField(target.getClass(), name);
            if (f != null && f.getType() == boolean.class) {
                f.setAccessible(true);
                f.setBoolean(target, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeInt(Object target, String name, int value) {
        try {
            Field f = findField(target.getClass(), name);
            if (f != null && f.getType() == int.class) {
                f.setAccessible(true);
                f.setInt(target, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void writeFloat(Object target, String name, float value) {
        try {
            Field f = findField(target.getClass(), name);
            if (f != null && f.getType() == float.class) {
                f.setAccessible(true);
                f.setFloat(target, value);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (String candidate : fieldAliases(name)) {
            for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
                try { return c.getDeclaredField(candidate); } catch (Throwable ignored) {}
            }
        }
        return null;
    }

    private static String[] fieldAliases(String name) {
        if ("dead".equals(name)) return new String[]{"dead", "f_20890_", "field_70128_L"};
        if ("removed".equals(name)) return new String[]{"removed", "f_146801_", "field_70128_L"};
        if ("deathTime".equals(name)) return new String[]{"deathTime", "f_20919_", "field_70725_aQ"};
        if ("health".equals(name)) return new String[]{"health", "f_20961_", "field_21132_I"};
        return new String[]{name};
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
}
