package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;
import java.lang.reflect.Field;
import java.util.Map;

/**
 * 血量终态写入器：只针对「已受保护实体」建立独立的权威血量值。
 *
 * <p>不按任何模组类名识别目标。当外部写入非法血量（NaN/Infinity/负数/0）时，
 * 通过 Unsafe 直接改写 LivingEntity 的 health 字段与同步数据，并阻断外部
 * 依赖 getHealth() 校验的反复重试。</p>
 */
public final class LoliHealthSink {

    private LoliHealthSink() {}

    private static volatile Object unsafe;
    private static volatile long healthOffset = -1L;
    private static volatile boolean offsetReady;
    private static volatile long lastLog;

    private static void init() {
        if (offsetReady) return;
        offsetReady = true;
        try {
            Class<?> u = Class.forName("sun.misc.Unsafe");
            Field f = u.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            unsafe = f.get(null);
            for (Class<?> c = net.minecraft.entity.LivingEntity.class;
                 c != null && c != Object.class; c = c.getSuperclass()) {
                for (Field field : c.getDeclaredFields()) {
                    if (field.getType() != float.class) continue;
                    String n = field.getName();
                    if (!"health".equals(n) && !"field_21122_".equals(n) && !"field_21122_".equals(n)) continue;
                    Method off = unsafe.getClass().getMethod("objectFieldOffset", Field.class);
                    off.setAccessible(true);
                    healthOffset = ((Number) off.invoke(unsafe, field)).longValue();
                    if (healthOffset >= 0L) break;
                }
                if (healthOffset >= 0L) break;
            }
        } catch (Throwable t) {
            LoliLog.info("healthSinkInit", "failed: " + t);
        }
    }

    /** 保护受保护实体的血量字段不被外部直接写成非法值；返回是否由本方法修复。 */
    public static boolean enforce(net.minecraft.entity.LivingEntity living) {
        if (living == null) return false;
        try {
            com.anotherstar.lolipickaxe.combat.LoliReflect.clearFilters();
        } catch (Throwable ignored) {
        }
        if (!Protection.isProtectedExact(living)) return false;
        init();
        float max = living.getMaxHealth();
        if (!Float.isFinite(max) || max < 1.0F) max = 20.0F;
        float raw = Execution.readHealthRaw(living);
        if (Float.isFinite(raw) && raw >= max) return false;
        boolean fixed = false;
        if (unsafe != null && healthOffset >= 0L) {
            try {
                Method put = unsafe.getClass().getMethod("putFloat", Object.class, long.class, float.class);
                put.setAccessible(true);
                put.invoke(unsafe, living, Long.valueOf(healthOffset), Float.valueOf(max));
                fixed = true;
            } catch (Throwable ignored) {
            }
        }
        if (!fixed) {
            try {
                com.anotherstar.lolipickaxe.combat.LoliSynchedData.setHealth(living, max);
            } catch (Throwable ignored) {
            }
        }
        try {
            com.anotherstar.lolipickaxe.combat.LoliSynchedData.setHealth(living, max);
        } catch (Throwable ignored) {
        }
        // 第 4 路径：直接修复同步数据 DataItem.value（对抗绕过 set() 的字段级写入）
        try { patchDataItem(living, max); } catch (Throwable ignored) {}
        // 第 5 路径：普通反射 Field.set（当 Unsafe 被收口时兜底）
        try {
            for (java.lang.reflect.Field f : LoliReflect.allFields(living.getClass())) {
                if (f.getType() != float.class) continue;
                String n = f.getName();
                if (!"health".equals(n) && !"f_20887_".equals(n) && !"field_21122_".equals(n)) continue;
                f.setAccessible(true);
                f.setFloat(living, max);
                break;
            }
        } catch (Throwable ignored) {}
        // 多路径终态兜底：同步数据 + 原生 setHealth 双写，
        // 即使某一条 Unsafe/反射入口被第三方收口，仍有其余路径维持不变量。
        try {
            boolean prev = com.anotherstar.lolipickaxe.combat.HealthGuard.beginHealthWrite();
            try { living.setHealth(max); }
            finally { com.anotherstar.lolipickaxe.combat.HealthGuard.endHealthWrite(prev); }
        } catch (Throwable ignored) {
        }
        try {
            if (living instanceof net.minecraft.entity.player.PlayerEntity) {
                net.minecraft.entity.player.PlayerEntity p = (net.minecraft.entity.player.PlayerEntity) living;
                p.deathTime = 0;
                p.hurtTime = 0;
            }
        } catch (Throwable ignored) {
        }
        long now = System.currentTimeMillis();
        if (now - lastLog > 3000L) {
            lastLog = now;
            LoliLog.info("healthSink",
                    "class=" + living.getClass().getName() + " raw=" + raw + " -> " + max
                            + " unsafe=" + (unsafe != null && healthOffset >= 0L));
        }
        return true;
    }

    /** 直接修复 SynchedEntityData 中血量 DataItem 的 value/dirty，不经过 set()。 */
    private static void patchDataItem(net.minecraft.entity.LivingEntity living, float max) {
        try {
            Object data = null;
            try { data = living.getClass().getMethod("getDataManager").invoke(living); }
            catch (Throwable ignored) { data = living.getClass().getMethod("getEntityData").invoke(living); }
            Field accField = null;
            for (String n : new String[]{"DATA_HEALTH_ID", "field_21122_", "field_21122_"}) {
                try { accField = net.minecraft.entity.LivingEntity.class.getDeclaredField(n); break; }
                catch (Throwable ignored) {}
            }
            if (accField == null) return;
            accField.setAccessible(true);
            Object acc = accField.get(null);
            Object items = null;
            for (Field f : allFields(data.getClass())) {
                if (f.getType().getName().contains("Int2Object") || f.getType().getName().contains("DataItem")) {
                    f.setAccessible(true);
                    Object v = f.get(data);
                    if (v instanceof Map || v.getClass().isArray()) { items = v; break; }
                }
            }
            if (items == null) return;
            int id = -1;
            for (Field f : allFields(acc.getClass())) {
                if (f.getType() == int.class || f.getType() == Integer.class) {
                    f.setAccessible(true);
                    Object v = f.get(acc);
                    if (v instanceof Number) { id = ((Number) v).intValue(); break; }
                }
            }
            if (id < 0) return;
            Object item = null;
            if (items instanceof Map) item = ((Map<?, ?>) items).get(Integer.valueOf(id));
            else if (items.getClass().isArray() && id < java.lang.reflect.Array.getLength(items)) {
                item = java.lang.reflect.Array.get(items, id);
            }
            if (item == null) return;
            for (Field f : allFields(item.getClass())) {
                f.setAccessible(true);
                if (f.getType() == float.class || f.getType() == Float.class) {
                    f.set(item, Float.valueOf(max));
                } else if (f.getType() == boolean.class) {
                    f.setBoolean(item, true);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static java.util.List<Field> allFields(Class<?> type) {
        java.util.List<Field> list = new java.util.ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { list.addAll(java.util.Arrays.asList(c.getDeclaredFields())); } catch (Throwable ignored) {}
        }
        return list;
    }
}
