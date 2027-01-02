package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;

/**
 * 渲染钩子：已判死实体隐藏、受保护实体强制渲染。
 *
 * <p>只做 O(1) 的墓碑查表（已判死 UUID 集合），不逐帧反射、不扫描字段，避免渲染热路径卡顿。</p>
 */
public final class LoliRenderHooks {

    private LoliRenderHooks() {}

    /** 已判死实体不渲染。 */
    public static boolean shouldHideRender(Object entity) {
        if (entity == null) return false;
        try {
            return LoliPurgeState.isDead(entity);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 受保护实体强制渲染（即使被外部设为不可见）。 */
    public static boolean forceRender(Object entity) {
        if (entity == null) return false;
        try {
            Class<?> prot = Class.forName("com.anotherstar.lolipickaxe.combat.Protection");
            for (Method m : prot.getMethods()) {
                if (!m.getName().equals("isProtectedExact")) continue;
                if (m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isAssignableFrom(entity.getClass())) continue;
                Object r = m.invoke(null, entity);
                return Boolean.TRUE.equals(r);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }
}
