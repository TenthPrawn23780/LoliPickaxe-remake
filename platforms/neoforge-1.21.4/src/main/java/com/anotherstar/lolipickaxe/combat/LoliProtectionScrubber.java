package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 周期自愈 + 状态锚点：对受保护玩家每 tick / 每帧维持生命状态，
 * 并防止外部改动关键字段（死亡字段、速度、最大生命等）。
 *
 * <p>全部按「白名单式状态应当是什么值」来修复，不识别任何模组身份。</p>
 */
public final class LoliProtectionScrubber {

    private LoliProtectionScrubber() {}

    private static final Map<UUID, float[]> LOCKED = new ConcurrentHashMap<UUID, float[]>();
    private static final int MAX_ENTRIES = 4096;

    /** 每 tick 自愈。 */
    public static void enforceTick(Object entity) {
        if (entity == null) return;
        try {
            UUID id = uuid(entity);
            if (id == null) return;
            float max = Math.max(1.0F, readFloat(entity, "getMaxHealth", 20.0F));
            float health = readFloat(entity, "getHealth", max);
            // 诱饵检测：与上次发布值不符说明被改过
            try {
                if (!LoliDecoyState.verify(id, health)) LoliTrap.hit(50);
            } catch (Throwable ignored) {}
            // 多副本生命保险库：优先用权威副本恢复血量
            if (LoliVault.has(id)) {
                float vaulted = LoliVault.get(id, health);
                if (Float.isFinite(vaulted) && vaulted > health) {
                    setHealth(entity, vaulted);
                    health = vaulted;
                }
            }
            if (!Float.isFinite(health) || health <= 0.0F) {
                setHealth(entity, max);
                health = max;
            }
            // 锁定记录：首次记录最大生命
            float[] lock = LOCKED.get(id);
            if (lock == null) {
                if (LOCKED.size() > MAX_ENTRIES) LOCKED.clear();
                lock = new float[]{max, max};
                LOCKED.put(id, lock);
            } else {
                lock[0] = Math.max(lock[0], max);
            }
            // 最大生命被外部压低时恢复（属性基值锚点）
            restoreMaxHealth(entity, lock[0]);

            // 死亡字段复位
            writeIntField(entity, "deathTime", 0);
            writeIntField(entity, "hurtTime", 0);
            // 受击无敌时间不强制清零（避免影响正常无敌帧）
            // 着火 / 空气 / 下落
            setRemainingFireTicks(entity, 0);
            setAirSupply(entity, readInt(entity, "getMaxAirSupply", 300));
            writeFloatField(entity, "fallDistance", 0.0F);
            // 食物
            Object food = invokeNoArg(entity, "getFoodData");
            if (food == null) food = invokeNoArg(entity, "getFoodStats");
            if (food != null) {
                invokeOne(food, "setFoodLevel", Integer.valueOf(20));
                invokeOne(food, "setSaturation", Float.valueOf(20.0F));
                invokeOne(food, "setFoodSaturationLevel", Float.valueOf(20.0F));
            }
            // 移除负面效果
            clearHarmfulEffects(entity);
            // 速度守卫：NaN / 过大速度归零
            sanitizeMotion(entity);
            // 移除/复活：若被标记移除或死亡，尝试恢复
            if (isRemoved(entity)) {
                writeBooleanField(entity, "removed", false);
            }
            // 记录权威血量到多副本保险库
            LoliVault.set(id, Math.max(health, max));
            // 生命锁 + Guard 对象
            LoliHealthLock.lock(id, Math.max(health, max));
            LoliHealthLock.checkAndFix(entity);
            LoliGuards.snapshotInventory(entity);
            LoliGuards.guardInventory(entity);
            LoliGuards.guardAttribute(entity);
            LoliSyncShadow.setHealth(id, Math.max(health, max));
            try { LoliDecoyState.publish(id, Math.max(health, max)); } catch (Throwable ignored) {}
        } catch (Throwable ignored) {
        }
    }

    /** 每帧自愈（客户端）。 */
    public static void enforceFrame(Object entity) {
        if (entity == null) return;
        try {
            float max = Math.max(1.0F, readFloat(entity, "getMaxHealth", 20.0F));
            float health = readFloat(entity, "getHealth", max);
            if (!Float.isFinite(health) || health <= 0.0F) {
                setHealth(entity, max);
            }
            writeIntField(entity, "deathTime", 0);
        } catch (Throwable ignored) {
        }
    }

    public static void forget(UUID id) {
        if (id != null) LOCKED.remove(id);
    }

    public static void prune() {
        if (LOCKED.size() > MAX_ENTRIES) LOCKED.clear();
    }

    /* ---------------- 具体修复 ---------------- */

    private static void restoreMaxHealth(Object entity, float target) {
        // 最大生命锚点由 keepAlive 的 setHealth 修复与属性守卫共同保证。
    }

    private static void clearHarmfulEffects(Object entity) {
        try {
            Object effects = invokeNoArg(entity, "getActiveEffects");
            if (!(effects instanceof Collection)) return;
            for (Object inst : new java.util.ArrayList<Object>((Collection<?>) effects)) {
                if (inst == null) continue;
                Object effect = invokeNoArg(inst, "getEffect");
                if (effect == null) effect = invokeNoArg(inst, "getPotion");
                if (effect == null) continue;
                if (!isHarmful(effect)) continue;
                // 移除该效果
                for (String name : new String[]{"removeEffect", "removePotionEffect", "m_21195_", "func_19551_"}) {
                    try {
                        for (Method m : entity.getClass().getMethods()) {
                            if (!m.getName().equals(name) || m.getParameterCount() != 1) continue;
                            if (!m.getParameterTypes()[0].isAssignableFrom(effect.getClass())) continue;
                            m.setAccessible(true);
                            m.invoke(entity, effect);
                            break;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static boolean isHarmful(Object effect) {
        try {
            Object category = invokeNoArg(effect, "getCategory");
            if (category instanceof Enum) {
                return ((Enum<?>) category).name().equals("HARMFUL");
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static void sanitizeMotion(Object entity) {
        try {
            Object motion = invokeNoArg(entity, "getDeltaMovement");
            if (motion == null) motion = invokeNoArg(entity, "getMotion");
            if (motion == null) return;
            double x = readDouble(motion, "x");
            double y = readDouble(motion, "y");
            double z = readDouble(motion, "z");
            if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)
                    || Math.abs(x) > 100.0 || Math.abs(y) > 100.0 || Math.abs(z) > 100.0) {
                zeroMotion(entity);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void zeroMotion(Object entity) {
        try {
            for (Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setDeltaMovement") || m.getName().equals("setMotion")) {
                    if (m.getParameterCount() == 3
                            && m.getParameterTypes()[0] == double.class
                            && m.getParameterTypes()[1] == double.class
                            && m.getParameterTypes()[2] == double.class) {
                        m.setAccessible(true);
                        m.invoke(entity, Double.valueOf(0), Double.valueOf(0), Double.valueOf(0));
                        return;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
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

    private static float readFloat(Object obj, String method, float def) {
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(method) && m.getParameterCount() == 0
                        && m.getReturnType() == float.class) {
                    m.setAccessible(true);
                    return ((Number) m.invoke(obj)).floatValue();
                }
            }
        } catch (Throwable ignored) {}
        return def;
    }

    private static int readInt(Object obj, String method, int def) {
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(method) && m.getParameterCount() == 0
                        && m.getReturnType() == int.class) {
                    m.setAccessible(true);
                    return ((Number) m.invoke(obj)).intValue();
                }
            }
        } catch (Throwable ignored) {}
        return def;
    }

    private static void setHealth(Object entity, float value) {
        try {
            for (Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setHealth") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == float.class) {
                    m.setAccessible(true);
                    m.invoke(entity, Float.valueOf(value));
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void setRemainingFireTicks(Object entity, int ticks) {
        try {
            for (Method m : entity.getClass().getMethods()) {
                if ((m.getName().equals("setRemainingFireTicks") || m.getName().equals("setFire"))
                        && m.getParameterCount() == 1 && m.getParameterTypes()[0] == int.class) {
                    m.setAccessible(true);
                    m.invoke(entity, Integer.valueOf(ticks));
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static void setAirSupply(Object entity, int air) {
        try {
            for (Method m : entity.getClass().getMethods()) {
                if (m.getName().equals("setAirSupply") && m.getParameterCount() == 1
                        && m.getParameterTypes()[0] == int.class) {
                    m.setAccessible(true);
                    m.invoke(entity, Integer.valueOf(air));
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static boolean isRemoved(Object entity) {
        try {
            Object v = invokeNoArg(entity, "isRemoved");
            if (v instanceof Boolean) return (Boolean) v;
        } catch (Throwable ignored) {}
        return false;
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
        } catch (Throwable ignored) {}
        return null;
    }

    private static Object invokeOneArg(Object obj, String name, Class<?> paramType) {
        if (obj == null) return null;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1) {
                    m.setAccessible(true);
                    return m.invoke(obj, paramType == null ? new Object[]{null} : new Object[]{paramType});
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void invokeOne(Object obj, String name, Object arg) {
        if (obj == null) return;
        try {
            for (Method m : obj.getClass().getMethods()) {
                if (m.getName().equals(name) && m.getParameterCount() == 1) {
                    Class<?> p = m.getParameterTypes()[0];
                    if (p.isPrimitive() && !(arg instanceof Number)) continue;
                    if (p == int.class && !(arg instanceof Integer)) continue;
                    if (p == float.class && !(arg instanceof Float)) continue;
                    m.setAccessible(true);
                    m.invoke(obj, arg);
                    return;
                }
            }
        } catch (Throwable ignored) {}
    }

    private static double readDouble(Object obj, String field) {
        try {
            Field f = findField(obj.getClass(), field);
            if (f != null) { f.setAccessible(true); return f.getDouble(obj); }
        } catch (Throwable ignored) {}
        return 0.0;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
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

    private static void writeFloatField(Object obj, String name, float value) {
        try {
            Field f = findField(obj.getClass(), name);
            if (f != null && f.getType() == float.class) { f.setAccessible(true); f.setFloat(obj, value); }
        } catch (Throwable ignored) {}
    }
}
