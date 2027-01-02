package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * 统一清除链：所有处决/移除路径的唯一终态入口。
 *
 * <p>热路径只做 O(1) 的登记与入队（墓碑、永久清除、生成否决、存在裁决、事件总线注销、
 * 强制死亡重试、分帧调度、死亡类型替换）；容器/对象图/幽灵等重清除交给
 * {@link LoliPurgeScheduler} 每 tick 限额执行，避免一次范围攻击把主线程拖死。</p>
 */
public final class LoliPurgeChain {

    private LoliPurgeChain() {}

    private static final java.util.Map<UUID, Long> LAST_PURGE = new java.util.concurrent.ConcurrentHashMap<UUID, Long>();

    /** 统一清除：给定世界与实体，执行完整终态链。 */
    public static void purge(Object level, Object entity) {
        if (entity == null) return;
        UUID id = uuid(entity);
        if (id != null) {
            long now = System.currentTimeMillis();
            Long last = LAST_PURGE.get(id);
            if (last != null && now - last < 50L) return;
            if (LAST_PURGE.size() > 8192) LAST_PURGE.clear();
            LAST_PURGE.put(id, now);
        }
        long gameTime = gameTime(level);
        try { LoliPurgeState.mark(id); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliPermanentClear", "mark", entity); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliSpawnVeto", "veto", entity); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliExistenceJudge", "judge", entity); } catch (Throwable ignored) {}
        try { LoliEventBusGuard.unregister(entity); } catch (Throwable ignored) {}
        try { LoliForceDeath.schedule(entity, gameTime); } catch (Throwable ignored) {}
        try { if (level != null) LoliEntityIndex.purge(level, entity); } catch (Throwable ignored) {}
        try { LoliKlassSwapProxy.swapDead(entity); } catch (Throwable ignored) {}
    }

    private static void invokeOne(String className, String methodName, Object arg) {
        if (arg == null) return;
        try {
            Class<?> c = Class.forName(className);
            for (Method m : c.getMethods()) {
                if (!m.getName().equals(methodName)) continue;
                if (m.getParameterCount() != 1) continue;
                if (!m.getParameterTypes()[0].isAssignableFrom(arg.getClass())) continue;
                m.setAccessible(true);
                m.invoke(null, arg);
                return;
            }
        } catch (Throwable ignored) {
        }
    }

    private static UUID uuid(Object entity) {
        if (entity == null) return null;
        try {
            for (String n : new String[]{"getUUID", "getUniqueID", "m_20148_", "func_110124_au"}) {
                try {
                    Object v = entity.getClass().getMethod(n).invoke(entity);
                    if (v instanceof UUID) return (UUID) v;
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static long gameTime(Object level) {
        try {
            long tick = LoliRuntime.currentTick();
            if (tick > 0L) return tick;
        } catch (Throwable ignored) {
        }
        if (level == null) return 0L;
        try {
            for (String n : new String[]{"getGameTime", "getTotalWorldTime", "m_46467_", "func_82737_E"}) {
                try {
                    Object v = level.getClass().getMethod(n).invoke(level);
                    if (v instanceof Number) return ((Number) v).longValue();
                } catch (Throwable ignored) {
                }
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }
}
