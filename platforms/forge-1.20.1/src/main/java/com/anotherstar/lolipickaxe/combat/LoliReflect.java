package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * 解除 JDK 反射过滤器。
 *
 * <p>第三方模组可以通过 {@code jdk.internal.reflect.Reflection.registerFieldsToFilter /
 * registerMethodsToFilter} 把某个类的字段/方法从反射结果里隐藏（{@code getDeclaredFields()}
 * 返回空）。这里用 {@code sun.misc.Unsafe} 的静态字段访问直接清空那两张过滤表，
 * 让反射重新可见，再继续做通用处理。</p>
 */
public final class LoliReflect {

    private LoliReflect() {}

    private static volatile Object unsafe;
    private static volatile boolean ready;
    private static volatile long lastClear;
    private static volatile boolean reported;
    private static volatile long lastDiag;

    private static void init() {
        if (ready) return;
        ready = true;
        try {
            Class<?> c = Class.forName("sun.misc.Unsafe");
            Field f = c.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            unsafe = f.get(null);
            if (unsafe == null) {
                LoliLog.info("reflectFail", "theUnsafe is null");
            }
        } catch (Throwable t) {
            LoliLog.info("reflectFail", "theUnsafe: " + t);
        }
    }

    /** 清空 JDK 反射过滤表；最多每 200ms 执行一次。 */
    public static void clearFilters() {
        init();
        if (unsafe == null) return;
        long now = System.currentTimeMillis();
        if (now - lastClear < 200L) return;
        lastClear = now;
        clearMap("jdk.internal.reflect.Reflection", "fieldFilterMap");
        clearMap("jdk.internal.reflect.Reflection", "methodFilterMap");
    }

    private static void clearMap(String className, String fieldName) {
        try {
            Class<?> c = Class.forName(className);
            Field f = c.getDeclaredField(fieldName);
            Object base = invoke(unsafe, "staticFieldBase", new Class<?>[]{Field.class}, new Object[]{f});
            Object offObj = invoke(unsafe, "staticFieldOffset", new Class<?>[]{Field.class}, new Object[]{f});
            if (!(offObj instanceof Number)) return;
            long off = ((Number) offObj).longValue();
            Object map = getObject(unsafe, base, off);
            if (map instanceof Map) {
                int before = ((Map<?, ?>) map).size();
                ((Map<?, ?>) map).clear();
                if (before > 0 && !reported) {
                    reported = true;
                    LoliLog.info("reflectClear", "cleared " + className + "." + fieldName + " entries=" + before);
                }
                return;
            }
            // 外部可能已将字段置为 null，或通过Unsafe写入了过滤表；直接替换成空表。
            java.util.HashMap<Object, Object> empty = new java.util.HashMap<Object, Object>();
            putObject(unsafe, base, off, empty);
            if (System.currentTimeMillis() - lastDiag > 10000L) {
                lastDiag = System.currentTimeMillis();
                LoliLog.log("reflectDiag", "replaced " + className + "." + fieldName
                        + " old=" + (map == null ? "null" : map.getClass().getName()));
            }
        } catch (Throwable t) {
            if (System.currentTimeMillis() - lastDiag > 10000L) {
                lastDiag = System.currentTimeMillis();
                LoliLog.log("reflectDiag", "clearMap " + fieldName + " err=" + t);
            }
        }
    }

    private static void putObject(Object u, Object base, long off, Object val) {
        invoke(u, "putObject", new Class<?>[]{Object.class, long.class, Object.class},
                new Object[]{base, Long.valueOf(off), val});
    }

    private static Object getObject(Object u, Object base, long off) {
        Object r = invoke(u, "getObject", new Class<?>[]{Object.class, long.class},
                new Object[]{base, Long.valueOf(off)});
        if (r != null) return r;
        return invoke(u, "getReference", new Class<?>[]{Object.class, long.class},
                new Object[]{base, Long.valueOf(off)});
    }

    private static Object invoke(Object target, String name, Class<?>[] types, Object[] args) {
        try {
            Method m = target.getClass().getMethod(name, types);
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (InvocationTargetException e) {
            LoliLog.log("reflectDiag", "invoke " + name + " err=" + e.getCause());
            return null;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
