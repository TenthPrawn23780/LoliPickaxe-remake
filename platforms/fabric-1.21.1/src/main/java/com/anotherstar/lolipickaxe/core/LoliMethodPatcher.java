package com.anotherstar.lolipickaxe.core;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 运行时类替换：注册类字节码替换表，转换/重转换时生效；
 * 支持从源码热编译后替换已加载类。
 */
public final class LoliMethodPatcher {

    private LoliMethodPatcher() {}

    private static final Map<String, byte[]> REPLACEMENTS = new ConcurrentHashMap<String, byte[]>();
    private static final int MAX = 1024;

    /** 注册替换字节码（className 可以是点号或斜杠形式）。 */
    public static void register(String className, byte[] bytes) {
        if (className == null || bytes == null) return;
        String key = className.replace('.', '/');
        if (REPLACEMENTS.size() > MAX) REPLACEMENTS.clear();
        REPLACEMENTS.put(key, bytes);
    }

    /** 转换时应用替换：返回非 null 表示应使用替换后的字节码。 */
    public static byte[] apply(String className, byte[] current) {
        if (className == null) return null;
        byte[] rep = REPLACEMENTS.get(className.replace('.', '/'));
        return rep == null ? null : rep.clone();
    }

    /** 从源码编译并替换类；若类已加载则触发重转换。 */
    public static boolean replaceSource(String className, String source) {
        try {
            Map<String, byte[]> map = LoliHotCompile.compile(className, source);
            byte[] bytes = map.get(className);
            if (bytes == null && !map.isEmpty()) bytes = map.values().iterator().next();
            if (bytes == null) return false;
            register(className, bytes);
            retransform(className);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 直接替换字节码；若类已加载则触发重转换。 */
    public static boolean replaceBytes(String className, byte[] bytes) {
        if (className == null || bytes == null) return false;
        register(className, bytes);
        retransform(className);
        return true;
    }

    public static boolean hasReplacement(String className) {
        return className != null && REPLACEMENTS.containsKey(className.replace('.', '/'));
    }

    public static void clear() {
        REPLACEMENTS.clear();
    }

    private static void retransform(String className) {
        try {
            Class<?> c = Class.forName(className);
            byte[] bytes = REPLACEMENTS.get(className.replace('.', '/'));
            // 双通道：优先 redefine；失败回退 retransform
            if (bytes != null) {
                try {
                    if (com.anotherstar.lolipickaxe.arch.LoliNativeBridge.redefineClass(c, bytes)) return;
                } catch (Throwable ignored) {
                }
            }
            com.anotherstar.lolipickaxe.arch.LoliNativeBridge.requestRetransform(c);
        } catch (Throwable ignored) {
        }
    }
}
