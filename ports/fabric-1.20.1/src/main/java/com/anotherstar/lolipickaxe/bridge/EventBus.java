package com.anotherstar.lolipickaxe.bridge;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 极简事件总线：登记带 {@link SubscribeEvent} 的静态方法，按优先级分发。 */
public final class EventBus {

    private record Listener(Method method, Class<?> eventType, EventPriority priority, boolean receiveCanceled) {}

    private static final List<Listener> LISTENERS = new ArrayList<>();

    private EventBus() {}

    /** 扫描并登记一个监听类。 */
    public static synchronized void register(Class<?> type) {
        for (Method method : type.getDeclaredMethods()) {
            SubscribeEvent annotation = method.getAnnotation(SubscribeEvent.class);
            if (annotation == null) continue;
            if (!Modifier.isStatic(method.getModifiers())) continue;
            Class<?>[] parameters = method.getParameterTypes();
            if (parameters.length != 1 || !Event.class.isAssignableFrom(parameters[0])) continue;
            try {
                method.setAccessible(true);
            } catch (Throwable ignored) {
                continue;
            }
            LISTENERS.add(new Listener(method, parameters[0], annotation.priority(), annotation.receiveCanceled()));
        }
        LISTENERS.sort(Comparator.comparingInt(listener -> listener.priority().ordinal()));
    }

    /** 分发事件；已取消的事件只交给 receiveCanceled=true 的监听器。 */
    public static void post(Event event) {
        if (event == null) return;
        List<Listener> snapshot;
        synchronized (EventBus.class) {
            snapshot = new ArrayList<>(LISTENERS);
        }
        for (Listener listener : snapshot) {
            if (!listener.eventType().isAssignableFrom(event.getClass())) continue;
            if (event.isCanceled() && !listener.receiveCanceled()) continue;
            try {
                listener.method().invoke(null, event);
            } catch (Throwable throwable) {
                com.anotherstar.lolipickaxe.LoliPickaxe.LOGGER.warn(
                        "[LoliPickaxe] 事件监听执行失败: {}", listener.method(), throwable);
            }
        }
    }
}
