package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;

/**
 * 实体门禁：拦截外部对受保护实体的伤害与非法伤害值（NaN/Infinity/非正数）。
 *
 * <p>受保护实体只在「内部写入」窗口内允许 hurt；外部 hurt 一律拒绝。</p>
 */
public final class LoliEntityGate {

    private LoliEntityGate() {}

    /** 返回 true 表示应拦截这次 hurt。 */
    public static boolean blockHurt(Object entity, float amount) {
        if (entity == null) return false;
        if (!Float.isFinite(amount) || amount <= 0.0F) {
            LoliLog.log("blockHurtBad", "class=" + entity.getClass().getName() + " amount=" + amount);
            return true;
        }
        try {
            if (isInternalWrite()) return false;
            if (isProtected(entity)) {
                LoliLog.log("blockHurt", "class=" + entity.getClass().getName() + " amount=" + amount);
                return true;
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private static boolean isInternalWrite() {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.combat.HealthGuard");
            Method m = c.getMethod("isHealthWriteAllowed");
            Object r = m.invoke(null);
            return Boolean.TRUE.equals(r);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean isProtected(Object entity) {
        try {
            Class<?> c = Class.forName("com.anotherstar.lolipickaxe.combat.Protection");
            for (Method m : c.getMethods()) {
                if (!m.getName().equals("isProtectedExact")) continue;
                if (m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isAssignableFrom(entity.getClass())) continue;
                return Boolean.TRUE.equals(m.invoke(null, entity));
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
