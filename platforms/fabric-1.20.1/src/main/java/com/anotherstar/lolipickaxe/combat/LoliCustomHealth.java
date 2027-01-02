package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * 自定义血量字段契约识别：某些实体把血量维护在自身 float/double 字段中，
 * 不走 SynchedEntityData。按「字段形状 + 与 getHealth() 数值一致」识别，
 * 不按任何模组名或类名硬编码。
 */
public final class LoliCustomHealth {

    private LoliCustomHealth() {}

    /** 找到与当前 getHealth() 数值一致的自定义血量字段并压零。 */
    public static void zeroCustomFields(Object target) {
        if (target == null) return;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        float current;
        try { current = ((net.minecraft.world.entity.LivingEntity) target).getHealth(); }
        catch (Throwable ignored) { return; }
        for (Field f : fields(target.getClass())) {
            int mod = f.getModifiers();
            if (java.lang.reflect.Modifier.isStatic(mod) || java.lang.reflect.Modifier.isFinal(mod)) continue;
            Class<?> t = f.getType();
            if (t != float.class && t != double.class && t != Float.class && t != Double.class) continue;
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            if (!n.contains("health") && !n.contains("hp") && !n.contains("healt")) continue;
            try {
                f.setAccessible(true);
                Object v = f.get(target);
                if (!(v instanceof Number)) continue;
                double d = ((Number) v).doubleValue();
                if (!Double.isFinite(d) || Math.abs(d - current) > 0.01D) continue;
                f.set(target, t == float.class || t == Float.class ? Float.valueOf(0.0F) : Double.valueOf(0.0D));
                LoliLog.log("customHealthZero", "class=" + target.getClass().getName() + " field=" + f.getName());
            } catch (Throwable ignored) {
            }
        }
    }

    private static List<Field> fields(Class<?> type) {
        List<Field> out = new ArrayList<Field>();
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { out.addAll(java.util.Arrays.asList(c.getDeclaredFields())); } catch (Throwable ignored) {}
        }
        return out;
    }

    /**
     * 通用 remove 守卫解除：某些实体用布尔字段阻止 remove/remove(RemovalReason)。
     * 按「字段名含 protect/remov/immort/immune + boolean 类型」识别并关闭，
     * 不按任何模组名或类名硬编码。
     */
    public static void zeroCustomGuards(Object target) {
        if (target == null) return;
        try { LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        for (Field f : fields(target.getClass())) {
            if (f.getType() != boolean.class && f.getType() != Boolean.class) continue;
            String n = f.getName().toLowerCase(java.util.Locale.ROOT);
            if (!(n.contains("protect") || n.contains("remov") || n.contains("immort") || n.contains("immune"))) continue;
            try {
                f.setAccessible(true);
                if (f.getBoolean(target)) {
                    f.setBoolean(target, false);
                    LoliLog.log("customGuardOff", "class=" + target.getClass().getName() + " field=" + f.getName());
                }
            } catch (Throwable ignored) {
            }
        }
    }
}
