package com.anotherstar.lolipickaxe.core;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.concurrent.ConcurrentHashMap;

/** 纯 Java Unsafe 字段访问加速；不可用时自动退回普通反射。 */
public final class LoliUnsafe {
    private static final Object UNSAFE;
    private static final boolean AVAILABLE;
    private static final java.util.Map<Field, Long> OFFSETS = new ConcurrentHashMap<>();
    private static final java.util.Map<String, Method> METHODS = new ConcurrentHashMap<>();

    static {
        Object u = null;
        try {
            Class<?> c = Class.forName("sun.misc.Unsafe");
            Field f = c.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            u = f.get(null);
        } catch (Throwable ignored) {
        }
        UNSAFE = u;
        AVAILABLE = u != null;
    }

    private LoliUnsafe() {}

    public static boolean available() { return AVAILABLE; }

    private static long offset(Field field) {
        try {
            Long old = OFFSETS.get(field);
            if (old != null) return old;
            Method m = method("objectFieldOffset", Field.class);
            long o = ((Number) LoliMethodHandles.invoke(UNSAFE, m, field)).longValue();
            OFFSETS.put(field, o);
            return o;
        } catch (Throwable ignored) {
            return -1L;
        }
    }

    private static Method method(String name, Class<?>... types) {
        try {
            String key = name + java.util.Arrays.toString(types);
            Method old = METHODS.get(key);
            if (old != null) return old;
            Method m = UNSAFE.getClass().getMethod(name, types);
            m.setAccessible(true);
            METHODS.put(key, m);
            return m;
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static boolean putBoolean(Object target, Field field, boolean value) {
        if (!AVAILABLE) return false;
        try {
            long o = offset(field);
            if (o < 0) return false;
            Method m = method("putBoolean", Object.class, long.class, boolean.class);
            if (m == null) return false;
            LoliMethodHandles.invoke(UNSAFE, m, target, o, value);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    public static boolean putInt(Object target, Field field, int value) {
        if (!AVAILABLE) return false;
        try {
            long o = offset(field);
            if (o < 0) return false;
            Method m = method("putInt", Object.class, long.class, int.class);
            if (m == null) return false;
            LoliMethodHandles.invoke(UNSAFE, m, target, o, value);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    public static boolean putFloat(Object target, Field field, float value) {
        if (!AVAILABLE) return false;
        try {
            long o = offset(field);
            if (o < 0) return false;
            Method m = method("putFloat", Object.class, long.class, float.class);
            if (m == null) return false;
            LoliMethodHandles.invoke(UNSAFE, m, target, o, value);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    public static boolean putDouble(Object target, Field field, double value) {
        if (!AVAILABLE) return false;
        try {
            long o = offset(field);
            if (o < 0) return false;
            Method m = method("putDouble", Object.class, long.class, double.class);
            if (m == null) return false;
            LoliMethodHandles.invoke(UNSAFE, m, target, o, value);
            return true;
        } catch (Throwable ignored) { return false; }
    }

    public static boolean putObject(Object target, Field field, Object value) {
        if (!AVAILABLE) return false;
        try {
            long o = offset(field);
            if (o < 0) return false;
            Method m = method("putObject", Object.class, long.class, Object.class);
            if (m == null) return false;
            LoliMethodHandles.invoke(UNSAFE, m, target, o, value);
            return true;
        } catch (Throwable ignored) { return false; }
    }
}
