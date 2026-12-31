package com.anotherstar.lolipickaxe.api;

/**
 * 反射桥：屏蔽不同 loader 的混淆映射差异。
 *
 * <p>Forge 用 {@code ObfuscationReflectionHelper.findMethod(Class, mappingName)}，
 * Fabric/NeoForge 用不同的映射工具或已反混淆的方法名。
 * 只有这一处需要按平台实现，处决核心 Execution 就能进入共享源码层。</p>
 */
public interface ReflectionBridge {

    /**
     * 在指定类（含父类）里按名字找方法；找不到返回 null。
     * @param owner 起始类
     * @param forgeName Forge 映射名（如 "unsetRemoved"）
     */
    java.lang.reflect.Method findMethod(Class<?> owner, String forgeName);
}
