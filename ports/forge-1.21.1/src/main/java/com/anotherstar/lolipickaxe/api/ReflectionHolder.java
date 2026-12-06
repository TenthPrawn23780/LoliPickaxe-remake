package com.anotherstar.lolipickaxe.api;

/** 反射桥注入点；未注入时用普通 Java 反射按名字查找（Fabric 映射下通常可用）。 */
public final class ReflectionHolder {

    private static volatile ReflectionBridge instance;

    private ReflectionHolder() {}

    public static void install(ReflectionBridge bridge) { instance = bridge; }

    public static java.lang.reflect.Method findMethod(Class<?> owner, String forgeName) {
        ReflectionBridge bridge = instance;
        if (bridge != null) {
            java.lang.reflect.Method m = bridge.findMethod(owner, forgeName);
            if (m != null) return m;
        }
        // 兜底：遍历类继承链按名字找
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
