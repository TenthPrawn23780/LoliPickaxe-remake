package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Method;
import java.util.UUID;

/**
 * 统一清除链：所有处决/移除路径的唯一终态入口。
 *
 * <p>合并原先分散在 Execution / LoliArtifact / LoliSpawnVeto 中的
 * 墓碑登记、永久清除、生成否决、存在裁决、容器清除、对象图清除、幽灵清除、
 * 事件总线注销、强制死亡重试、分帧调度与死亡类型替换。</p>
 */
public final class LoliPurgeChain {

    private LoliPurgeChain() {}

    /** 统一清除：给定世界与实体，执行完整终态链。 */
    public static void purge(Object level, Object entity) {
        if (entity == null) return;
        UUID id = uuid(entity);
        long gameTime = gameTime(level);
        try { LoliPurgeState.mark(id); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliPermanentClear", "mark", entity); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliSpawnVeto", "veto", entity); } catch (Throwable ignored) {}
        try { invokeOne("com.anotherstar.lolipickaxe.combat.LoliExistenceJudge", "judge", entity); } catch (Throwable ignored) {}
        try { LoliContainerPurge.purge(level, entity); } catch (Throwable ignored) {}
        try { LoliFullPurge.purge(level, entity); } catch (Throwable ignored) {}
        try { LoliGhostPurge.sweep(entity, id); } catch (Throwable ignored) {}
        try { LoliEventBusGuard.unregister(entity); } catch (Throwable ignored) {}
        try { LoliForceDeath.schedule(entity, gameTime); } catch (Throwable ignored) {}
        try { LoliPurgeScheduler.submit(entity, gameTime); } catch (Throwable ignored) {}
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
            for (String n : new String[]{"getUUID", "getUniqueID"}) {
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
        if (level == null) return 0L;
        try {
            for (String n : new String[]{"getGameTime", "getTotalWorldTime"}) {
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
