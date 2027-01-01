package com.anotherstar.lolipickaxe.arch;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;

/**
 * 隐藏代理：把对象包成动态代理，对外只暴露接口、隐藏真实类与内部实现；
 * 可被安全解包用于事件总线注销等操作。
 */
public final class LoliPluginProxy {

    private LoliPluginProxy() {}

    private static final class Handler implements InvocationHandler {
        final Object target;
        Handler(Object target) { this.target = target; }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) throws Throwable {
            if (method.getName().equals("hashCode")) return System.identityHashCode(proxy);
            if (method.getName().equals("equals")) return proxy == args[0];
            if (method.getName().equals("toString")) return "LoliProxy@" + Integer.toHexString(System.identityHashCode(proxy));
            try {
                return method.invoke(target, args);
            } catch (InvocationTargetException e) {
                throw e.getCause();
            }
        }
    }

    /** 用目标对象的全部接口包装成隐藏代理。 */
    public static Object wrap(Object target) {
        if (target == null) return null;
        Class<?>[] ifaces = target.getClass().getInterfaces();
        if (ifaces == null || ifaces.length == 0) return target;
        try {
            return Proxy.newProxyInstance(target.getClass().getClassLoader(), ifaces, new Handler(target));
        } catch (Throwable ignored) {
            return target;
        }
    }

    /** 解包隐藏代理，返回真实对象；不是代理则原样返回。 */
    public static Object unwrap(Object obj) {
        if (obj == null) return null;
        try {
            if (Proxy.isProxyClass(obj.getClass())) {
                InvocationHandler h = Proxy.getInvocationHandler(obj);
                if (h instanceof Handler) return ((Handler) h).target;
            }
        } catch (Throwable ignored) {
        }
        return obj;
    }

    public static boolean isProxy(Object obj) {
        return obj != null && Proxy.isProxyClass(obj.getClass());
    }

    public static Object call(Object target, String method, Object... args) {
        Object real = unwrap(target);
        if (real == null) return null;
        try {
            for (Method m : real.getClass().getMethods()) {
                if (!m.getName().equals(method)) continue;
                if (m.getParameterCount() != args.length) continue;
                m.setAccessible(true);
                return m.invoke(real, args);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
