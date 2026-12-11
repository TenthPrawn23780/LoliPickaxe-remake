package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.config.LoliConfig;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 事件层读取配置的兼容入口。
 *
 * <p>1.16.5 的 {@link LoliConfig} 目前还是只保留核心字段的 stub，而事件层要用到
 * 掉落、范围、飞行、提示等配置项。这里不直接引用尚未存在的字段，而是按 1.20.1
 * 的字段名反射读取：字段已接入时使用配置值，未接入时回落到 1.20.1 的默认值。
 * 这样事件层可以在不修改 config 包的前提下独立编译，配置系统补齐后会自动生效。</p>
 */
final class EventSettings {

    private static final Object MISSING = new Object();
    private static final Map<String, Object> CACHE = new ConcurrentHashMap<String, Object>();

    private EventSettings() {
    }

    private static Field field(String name) {
        Object cached = CACHE.get(name);
        if (cached == null) {
            Field found = lookup(name);
            cached = found == null ? MISSING : found;
            CACHE.put(name, cached);
        }
        return cached == MISSING ? null : (Field) cached;
    }

    private static Field lookup(String name) {
        try {
            Field field = LoliConfig.class.getDeclaredField(name);
            if (!Modifier.isStatic(field.getModifiers())) return null;
            field.setAccessible(true);
            return field;
        } catch (Throwable ignored) {
            return null;
        }
    }

    static boolean getBoolean(String name, boolean fallback) {
        Field field = field(name);
        if (field == null || field.getType() != boolean.class) return fallback;
        try {
            return field.getBoolean(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static int getInt(String name, int fallback) {
        Field field = field(name);
        if (field == null || field.getType() != int.class) return fallback;
        try {
            return field.getInt(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static double getDouble(String name, double fallback) {
        Field field = field(name);
        if (field == null || field.getType() != double.class) return fallback;
        try {
            return field.getDouble(null);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static String getString(String name, String fallback) {
        Field field = field(name);
        if (field == null || field.getType() != String.class) return fallback;
        try {
            Object value = field.get(null);
            return value == null ? fallback : (String) value;
        } catch (Throwable ignored) {
            return fallback;
        }
    }
}
