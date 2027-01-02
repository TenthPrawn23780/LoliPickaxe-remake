package com.anotherstar.lolipickaxe.combat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * 通用反射通道：直接以 Unsafe 定位 JDK 反射过滤表并清空，
 * 同时提供绕过过滤表的字段枚举（仅对目标类按需调用，不做全类加载器扫描）。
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
            Field uf = u.getDeclaredField("theUnsafe");
            uf.setAccessible(true);
            unsafe = uf.get(null);

            // 与 omnimobs ImplLookupProvider 同一手法：Field + Unsafe，不调用 setAccessible。
            Field impl = MethodHandles.Lookup.class.getDeclaredField("IMPL_LOOKUP");
            Object base = invoke(unsafe, "staticFieldBase", new Class<?>[]{Field.class}, new Object[]{impl});
            Object off = invoke(unsafe, "staticFieldOffset", new Class<?>[]{Field.class}, new Object[]{impl});
            if (base != null && off instanceof Number) {
                MethodHandles.Lookup lookup = (MethodHandles.Lookup)
                        invoke(unsafe, "getObject", new Class<?>[]{Object.class, long.class},
                                new Object[]{base, ((Number) off).longValue()});
                if (lookup != null) {
                    declaredFields0 = lookup.findVirtual(Class.class, "getDeclaredFields0",
                            MethodType.methodType(Field[].class, boolean.class));
                    LoliLog.info("reflectImplLookup", "obtained IMPL_LOOKUP via Unsafe");
                }
            }
        } catch (Throwable t) {
            LoliLog.info("reflectFail", "init lookup: " + t);
        }
        try {
            Class<?> reflection = Class.forName("jdk.internal.reflect.Reflection");
            for (String name : new String[]{"fieldFilterMap", "methodFilterMap"}) {
                try {
                    Field fld = reflection.getDeclaredField(name);
                    long o = offsetOf(fld);
                    Object b = baseOf(fld);
                    if ("fieldFilterMap".equals(name)) {
                        fieldFilterField = fld; fieldFilterOffset = o; fieldFilterBase = b;
                    } else {
                        methodFilterField = fld; methodFilterOffset = o; methodFilterBase = b;
                    }
                } catch (Throwable ignored) {}
            }
            if (fieldFilterField == null || methodFilterField == null) {
                LoliLog.info("reflectFail", "filter fields not found");
            }
        } catch (Throwable t) {
            LoliLog.info("reflectFail", "init maps: " + t);
        }
    }

    private static long offsetOf(Field f) {
        Object r = invoke(unsafe, "objectFieldOffset", new Class<?>[]{Field.class}, new Object[]{f});
        return r instanceof Number ? ((Number) r).longValue() : -1L;
    }

    private static Object baseOf(Field f) {
        return invoke(unsafe, "staticFieldBase", new Class<?>[]{Field.class}, new Object[]{f});
    }

    /** 枚举单个类的全部字段，绕过 JDK 反射过滤表。 */
    public static Field[] allFields(Class<?> type) {
        if (type == null) return new Field[0];
        MethodHandle mh = declaredFields0;
        if (mh != null) {
            try { return (Field[]) mh.invoke(type, false); } catch (Throwable ignored) {}
        }
        try { return type.getDeclaredFields(); } catch (Throwable ignored) { return new Field[0]; }
    }

    /** 清空 JDK 反射过滤表；最多每 2 秒执行一次（低频，避免卡顿）。 */
    public static void clearFilters() {
        init();
        if (unsafe == null || fieldFilterBase == null) return;
        long now = System.currentTimeMillis();
        if (now - lastClear < 2000L) return;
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
