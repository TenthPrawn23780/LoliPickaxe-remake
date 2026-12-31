package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ReflectionBridge;

/** Fabric 实现：官方映射下直接用普通反射，ReflectionHolder 已有兜底。 */
public final class FabricReflectionBridge implements ReflectionBridge {

    public static final FabricReflectionBridge INSTANCE = new FabricReflectionBridge();

    private FabricReflectionBridge() {}

    @Override
    public java.lang.reflect.Method findMethod(Class<?> owner, String forgeName) {
        for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                java.lang.reflect.Method m = c.getDeclaredMethod(forgeName);
                m.setAccessible(true);
                return m;
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
