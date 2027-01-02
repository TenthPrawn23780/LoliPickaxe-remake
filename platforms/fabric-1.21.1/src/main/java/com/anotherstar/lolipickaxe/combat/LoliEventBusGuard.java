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
    /** 最初捕获的原版事件总线引用；用于识别总线被外部替换。 */
    private static volatile Object ORIGINAL_BUS;
    private static volatile long lastRestoreLog;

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

    /** 尽早记录原始事件总线（必须在任何外部模组替换之前调用）。 */
    public static void captureOriginal() {
        try {
            Class<?> c = Class.forName("net.minecraftforge.common.MinecraftForge");
            Field f = c.getField("EVENT_BUS");
            ORIGINAL_BUS = f.get(null);
        } catch (Throwable ignored) {
        }
    }

    /** 保护总线不被关闭，且被外部替换时立即恢复原版引用。 */
    public static void protectBus() {
        Object bus = eventBus();
        if (bus == null) return;
        try {
            if (ORIGINAL_BUS != null && eventBus != ORIGINAL_BUS) {
                Class<?> c = Class.forName("net.minecraftforge.common.MinecraftForge");
                Field f = c.getField("EVENT_BUS");
                LoliReflect.clearFilters();
                f.set(null, ORIGINAL_BUS);
                eventBus = ORIGINAL_BUS;
                long now = System.currentTimeMillis();
                if (now - lastRestoreLog > 5000L) {
                    lastRestoreLog = now;
                    LoliLog.info("busRestore", "restored from=" + bus.getClass().getName());
                }
            }
        } catch (Throwable t) {
            LoliLog.log("busRestoreErr", String.valueOf(t));
        }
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
            if (ORIGINAL_BUS == null) ORIGINAL_BUS = eventBus;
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
