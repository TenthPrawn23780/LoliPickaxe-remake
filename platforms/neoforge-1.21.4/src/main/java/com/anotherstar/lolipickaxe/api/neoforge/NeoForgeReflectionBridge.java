package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.ReflectionBridge;

/**
 * NeoForge 反射桥。
 *
 * <p>NeoForge 1.20.2 起运行时就是官方（mojmap）名字，不存在 SRG 混淆名，
 * 因此直接沿继承链按方法名查找即可，不需要 ObfuscationReflectionHelper。</p>
 */
public final class NeoForgeReflectionBridge implements ReflectionBridge {

    public static final NeoForgeReflectionBridge INSTANCE = new NeoForgeReflectionBridge();

    private NeoForgeReflectionBridge() {}

    @Override
    public java.lang.reflect.Method findMethod(Class<?> owner, String forgeName) {
        if (owner == null || forgeName == null || forgeName.isEmpty()) return null;
        for (Class<?> type = owner; type != null && type != Object.class; type = type.getSuperclass()) {
            try {
                java.lang.reflect.Method method = type.getDeclaredMethod(forgeName);
                method.setAccessible(true);
                return method;
            } catch (Throwable ignored) {
                // 当前类没有，继续往父类找。
            }
        }
        return null;
    }
}
