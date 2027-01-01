package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;

/**
 * 事件总线守卫：对已被判死的目标取消事件注册；保护总线不被关闭。
 *
 * <p>依据的是「Forge 事件总线」这一通用基础设施，不识别任何模组身份。</p>
 */
public final class LoliEventBusGuard {

    private LoliEventBusGuard() {}

    private static volatile Object eventBus;
    private static volatile boolean lookedUp;

    /** 对目标取消事件注册。 */
    public static void unregister(Object target) {
        if (target == null) return;
        try { target = com.anotherstar.lolipickaxe.arch.LoliPluginProxy.unwrap(target); } catch (Throwable ignored) {}
        Object bus = eventBus();
        if (bus == null) return;
        try {
            Method m = bus.getClass().getMethod("unregister", Object.class);
            m.invoke(bus, target);
        } catch (Throwable ignored) {
        }
    }

    /** 保护总线不被关闭（若 shutdown 为 true 则复位）。 */
    public static void protectBus() {
        Object bus = eventBus();
        if (bus == null) return;
        try {
            Field f = findField(bus.getClass(), "shutdown");
            if (f != null && f.getType() == boolean.class) {
                f.setAccessible(true);
                if (f.getBoolean(bus)) f.setBoolean(bus, false);
            }
        } catch (Throwable ignored) {
        }
    }

    private static Object eventBus() {
        if (lookedUp) return eventBus;
        lookedUp = true;
        try {
            Class<?> c = Class.forName("net.minecraftforge.common.MinecraftForge");
            Field f = c.getField("EVENT_BUS");
            eventBus = f.get(null);
        } catch (Throwable ignored) {
        }
        return eventBus;
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try { return c.getDeclaredField(name); } catch (Throwable ignored) {}
        }
        return null;
    }
}
