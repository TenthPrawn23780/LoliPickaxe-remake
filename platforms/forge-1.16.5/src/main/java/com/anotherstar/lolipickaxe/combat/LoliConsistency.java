package com.anotherstar.lolipickaxe.combat;

import java.util.UUID;

/**
 * 多方一致性验证。
 *
 * <p>判定「真正清除」与「真正存活」都不能只看单一观察来源。
 * 这里统一收集服务端世界查询、实体索引、客户端观察三方面的结果，
 * 只有相互一致时才承认结论。</p>
 *
 * <p>只依赖公开的游戏状态，不读取任何外部模组的内部实现。</p>
 */
public final class LoliConsistency {

    private LoliConsistency() {}

    /** 一致性观察结果。 */
    public static final class Observation {
        public final float health;
        public final boolean alive;
        public final boolean dying;
        public final boolean removed;
        public final boolean presentInWorld;
        public final boolean clientPresent;

        public Observation(float health, boolean alive, boolean dying, boolean removed,
                           boolean presentInWorld, boolean clientPresent) {
            this.health = health;
            this.alive = alive;
            this.dying = dying;
            this.removed = removed;
            this.presentInWorld = presentInWorld;
            this.clientPresent = clientPresent;
        }
    }

    /** 是否可以确认目标已被真正清除。 */
    public static boolean confirmedCleared(Observation observation) {
        if (observation == null) return false;
        if (observation.presentInWorld) return false;
        if (observation.clientPresent) return false;
        return observation.removed || !observation.alive;
    }

    /** 是否可以确认目标真正存活（生命 + 功能 + 同步同时成立）。 */
    public static boolean confirmedAlive(Observation observation) {
        if (observation == null) return false;
        if (!Float.isFinite(observation.health) || observation.health <= 0.0F) return false;
        if (!observation.alive) return false;
        if (observation.dying) return false;
        if (observation.removed) return false;
        if (!observation.presentInWorld) return false;
        return true;
    }

    /** 观察结果的类型。 */
    public static LoliOutcome.Kind classify(Observation observation) {
        if (observation == null) return LoliOutcome.Kind.UNKNOWN;
        return LoliOutcome.classify(observation.health, 0.0F, observation.alive,
                observation.dying, observation.removed, observation.presentInWorld);
    }

    /** 目标的世界查询结果。 */
    public static boolean presentInWorld(Object level, UUID id) {
        if (level == null || id == null) return false;
        try {
            java.lang.reflect.Method method = level.getClass().getMethod("getEntity", java.util.UUID.class);
            Object entity = method.invoke(level, id);
            return entity != null;
        } catch (Throwable ignored) {
        }
        return false;
    }
}
