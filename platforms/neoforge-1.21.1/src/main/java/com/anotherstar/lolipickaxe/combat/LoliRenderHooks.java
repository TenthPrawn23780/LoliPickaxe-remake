package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;

/**
 * 渲染钩子：已判死实体隐藏、受保护实体强制渲染。
 */
public final class LoliRenderHooks {

    private LoliRenderHooks() {}

    /** 已判死/已移除实体不渲染。 */
    public static boolean shouldHideRender(Object entity) {
        try {
            if (LoliPurgeState.isDead(entity)) return true;
        } catch (Throwable ignored) {
        }
        if (entity == null) return false;
        try {
            for (String n : new String[]{"isRemoved", "m_213877_"}) {
                try {
                    Object r = entity.getClass().getMethod(n).invoke(entity);
                    if (Boolean.TRUE.equals(r)) return true;
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            for (String fname : new String[]{"removed", "f_146801_", "field_146801_"}) {
                for (Class<?> c = entity.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
                    try {
                        java.lang.reflect.Field f = c.getDeclaredField(fname);
                        if (f.getType() == boolean.class) {
                            f.setAccessible(true);
                            if (f.getBoolean(entity)) return true;
                            break;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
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
