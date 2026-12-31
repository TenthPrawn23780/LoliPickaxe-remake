package com.anotherstar.lolipickaxe.core;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 纯 Java MethodHandles 调用缓存；不可用时自动退回 Method.invoke。 */
public final class LoliMethodHandles {
    private static final Map<String, Object> CACHE = new ConcurrentHashMap<>();

    private LoliMethodHandles() {}

    public static Object invoke(Object target, Method method, Object... args) throws Throwable {
        String key = target.getClass().getName() + "#" + method.getName() + Arrays.toString(method.getParameterTypes());
        Object cached = CACHE.get(key);
        if (cached == null) {
            try {
                cached = MethodHandles.lookup().unreflect(method);
            } catch (Throwable ignored) {
                cached = Boolean.FALSE;
            }
            CACHE.put(key, cached);
        }
        if (cached instanceof MethodHandle) {
            return ((MethodHandle) cached).invokeWithArguments(args);
        }
        return method.invoke(target, args);
    }
}
