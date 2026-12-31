package com.anotherstar.lolipickaxe.bridge;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** 极简事件总线：登记带 {@link SubscribeEvent} 的静态方法，按优先级分发。 */
public final class EventBus {

    private record Listener(Method method, Class<?> eventType, EventPriority priority, boolean receiveCanceled) {}

    private static final Object LOCK = new Object();
    /** 不可变监听器快照：post 时只读，不再每次复制列表/加锁。 */
    private static volatile Listener[] LISTENERS = new Listener[0];
    /** 已经登记过的方法：重复 register 同一类不会重复挂监听器。 */
    private static final Set<Method> REGISTERED = new HashSet<>();
    /** 事件类型 -> 匹配的监听器，避免每次事件都遍历全部监听器做类型判断。 */
    private static final Map<Class<?>, Listener[]> MATCH_CACHE = new ConcurrentHashMap<>();

    private EventBus() {}

    /** 扫描并登记一个监听类。 */
    public static void register(Class<?> type) {
        if (type == null) return;
        synchronized (LOCK) {
            List<Listener> next = new ArrayList<>(Arrays.asList(LISTENERS));
            boolean changed = false;
            for (Method method : type.getDeclaredMethods()) {
                SubscribeEvent annotation = method.getAnnotation(SubscribeEvent.class);
                if (annotation == null) continue;
                if (!Modifier.isStatic(method.getModifiers())) continue;
                Class<?>[] parameters = method.getParameterTypes();
                if (parameters.length != 1 || !Event.class.isAssignableFrom(parameters[0])) continue;
                if (!REGISTERED.add(method)) continue;
                try {
                    method.setAccessible(true);
                } catch (Throwable ignored) {
                    REGISTERED.remove(method);
                    continue;
                }
                next.add(new Listener(method, parameters[0], annotation.priority(), annotation.receiveCanceled()));
                changed = true;
            }
            if (!changed) return;
            next.sort(Comparator.comparingInt(listener -> listener.priority().ordinal()));
            LISTENERS = next.toArray(new Listener[0]);
            MATCH_CACHE.clear();
        }
    }

    /** 分发事件；已取消的事件只交给 receiveCanceled=true 的监听器。 */
    public static void post(Event event) {
        if (event == null) return;
        Listener[] all = LISTENERS;
        if (all.length == 0) return;
        Class<?> eventClass = event.getClass();
        Listener[] matching = MATCH_CACHE.get(eventClass);
        if (matching == null) {
            List<Listener> found = new ArrayList<>(4);
            for (Listener listener : all) {
                if (listener.eventType().isAssignableFrom(eventClass)) found.add(listener);
            }
            matching = found.toArray(new Listener[0]);
            MATCH_CACHE.put(eventClass, matching);
        }
        for (Listener listener : matching) {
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
