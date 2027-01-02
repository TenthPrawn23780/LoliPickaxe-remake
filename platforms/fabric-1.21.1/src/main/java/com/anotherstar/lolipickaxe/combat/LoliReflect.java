package com.anotherstar.lolipickaxe.combat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 通用反射通道：通过 JVM 自身的字段枚举入口绕过「反射过滤表」，
 * 并清空 JDK 的 fieldFilterMap / methodFilterMap，让反射恢复可见。
 *
 * <p>不识别任何模组身份，只使用 JVM 标准结构。</p>
 */
public final class LoliReflect {

    private LoliReflect() {}

    private static volatile Object unsafe;
    private static volatile MethodHandle declaredFields0;
    private static volatile Field fieldFilterField;
    private static volatile Field methodFilterField;
    private static volatile long fieldFilterOffset = -1L;
    private static volatile long methodFilterOffset = -1L;
    private static volatile Object fieldFilterBase;
    private static volatile Object methodFilterBase;
    private static volatile boolean ready;
    private static volatile long lastClear;
    private static volatile boolean reported;

    private static void init() {
        if (ready) return;
        ready = true;
        try {
            Class<?> u = Class.forName("sun.misc.Unsafe");
            Field f = u.getDeclaredField("theUnsafe");
            f.setAccessible(true);
            unsafe = f.get(null);
            // Unsafe 静态字段偏移：不需要 setAccessible，不受模块 opens 限制，
            // 也不受 jdk.internal.reflect.Reflection 过滤表影响。
            Method off = unsafe.getClass().getMethod("objectFieldOffset", Field.class);
            off.setAccessible(true);
            Method base = unsafe.getClass().getMethod("staticFieldBase", Field.class);
            base.setAccessible(true);
            Class<?> reflection = Class.forName("jdk.internal.reflect.Reflection");
            for (Field fld : reflection.getDeclaredFields()) {
                if ("fieldFilterMap".equals(fld.getName())) {
                    fieldFilterField = fld;
                    fieldFilterOffset = ((Number) off.invoke(unsafe, fld)).longValue();
                    fieldFilterBase = base.invoke(unsafe, fld);
                } else if ("methodFilterMap".equals(fld.getName())) {
                    methodFilterField = fld;
                    methodFilterOffset = ((Number) off.invoke(unsafe, fld)).longValue();
                    methodFilterBase = base.invoke(unsafe, fld);
                }
            }
            // IMPL_LOOKUP 仅在模块已 opens 时可用；失败则依赖普通反射 + Unsafe 偏移。
            try {
                Field impl = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
                impl.setAccessible(true);
                MethodHandles.Lookup lookup = (MethodHandles.Lookup) impl.get(null);
                declaredFields0 = lookup.findVirtual(Class.class, "getDeclaredFields0",
                        MethodType.methodType(Field[].class, boolean.class));
            } catch (Throwable ignored) {
            }
            if (fieldFilterField == null || methodFilterField == null) {
                LoliLog.info("reflectFail", "filter fields not found");
            }
        } catch (Throwable t) {
            LoliLog.info("reflectFail", "init: " + t);
        }
    }

    /** 枚举类的全部字段，绕过 JDK 反射过滤表。 */
    public static Field[] allFields(Class<?> type) {
        if (type == null) return new Field[0];
        try {
            MethodHandle mh = declaredFields0;
            if (mh == null) return type.getDeclaredFields();
            return (Field[]) mh.invoke(type, false);
        } catch (Throwable ignored) {
            try { return type.getDeclaredFields(); } catch (Throwable ignored2) { return new Field[0]; }
        }
    }

    /** 清空 JDK 反射过滤表；最多每 200ms 执行一次。 */
    public static void clearFilters() {
        init();
        if (unsafe == null || fieldFilterField == null) return;
        long now = System.currentTimeMillis();
        if (now - lastClear < 200L) return;
        lastClear = now;
        clearMap(fieldFilterBase, fieldFilterOffset, "fieldFilterMap");
        clearMap(methodFilterBase, methodFilterOffset, "methodFilterMap");
    }

    private static void clearMap(Object base, long off, String label) {
        if (base == null || off < 0L) return;
        try {
            Object map = getObject(unsafe, base, off);
            if (map instanceof Map) {
                int before = ((Map<?, ?>) map).size();
                ((Map<?, ?>) map).clear();
                if (before > 0 && !reported) {
                    reported = true;
                    LoliLog.info("reflectClear", "cleared " + label + " entries=" + before);
                }
            } else {
                putObject(unsafe, base, off, new java.util.HashMap<Object, Object>());
                if (!reported) {
                    reported = true;
                    LoliLog.info("reflectReplace", "replaced " + label + " old=" + (map == null ? "null" : map.getClass().getName()));
                }
            }
        } catch (Throwable t) {
            LoliLog.log("reflectDiag", "clearMap " + label + " err=" + t);
        }
    }

    private static Object getObject(Object u, Object base, long off) {
        Object r = invoke(u, "getObject", new Class<?>[]{Object.class, long.class},
                new Object[]{base, Long.valueOf(off)});
        if (r != null) return r;
        return invoke(u, "getReference", new Class<?>[]{Object.class, long.class},
                new Object[]{base, Long.valueOf(off)});
    }

    private static void putObject(Object u, Object base, long off, Object val) {
        invoke(u, "putObject", new Class<?>[]{Object.class, long.class, Object.class},
                new Object[]{base, Long.valueOf(off), val});
    }

    private static Object invoke(Object target, String name, Class<?>[] types, Object[] args) {
        try {
            Method m = target.getClass().getMethod(name, types);
            m.setAccessible(true);
            return m.invoke(target, args);
        } catch (Throwable ignored) {
            return null;
        }
    }
}
