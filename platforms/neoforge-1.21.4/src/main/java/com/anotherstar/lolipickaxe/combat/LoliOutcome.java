package com.anotherstar.lolipickaxe.combat;

/**
 * 攻击结果观察与下一步路径选择。
 *
 * <p>关键点：依据「观察到的游戏状态」选择下一步原理，而不是依据「对手是谁」。
 * 观察依据全部是公开的游戏状态（生命、存活判定、死亡判定、移除判定、世界查询）。</p>
 */
public final class LoliOutcome {

    private LoliOutcome() {}

    /** 一次攻击后观察到的目标状态。 */
    public enum Kind {
        /** 目标已死亡且不在世界中。 */
        KILLED,
        /** 目标被移除但仍可被恢复。 */
        REMOVED,
        /** 目标生命归零却仍在活动。 */
        ZOMBIE_LIFE,
        /** 目标直接恢复到正常状态。 */
        SURVIVED,
        /** 目标被保护机制拒绝。 */
        PROTECTED,
        /** 状态不明。 */
        UNKNOWN
    }

    /** 下一步应使用的处决原理。 */
    public enum Path {
        /** 生命路径：写血量。 */
        HEALTH,
        /** 死亡路径：走死亡结算。 */
        DEATH,
        /** 移除路径：走实体移除。 */
        REMOVAL,
        /** 压制路径：目标无法被消灭，转为剥夺其战斗能力。 */
        SUPPRESSION,
        /** 已完成。 */
        DONE
    }

    /**
     * 根据观察结果选择下一步原理。
     *
     * <p>这是「多态处决」：不同结果对应不同的通用机制，不针对任何特定实现。</p>
     */
    public static Path next(Kind kind) {
        switch (kind) {
            case KILLED:
                return Path.DONE;
            case ZOMBIE_LIFE:
                // 生命归零却仍活动：说明死亡判定被接管，改走死亡流程。
                return Path.DEATH;
            case PROTECTED:
                // 明确被保护机制拒绝：改走移除路径。
                return Path.REMOVAL;
            case REMOVED:
                // 已移除：还要确认不会重新出现，否则继续。
                return Path.REMOVAL;
            case SURVIVED:
            case UNKNOWN:
            default:
                // 完全无效：先加大力量走死亡路径。
                return Path.DEATH;
        }
    }

    /** 由一次观察生成结果类型。 */
    public static Kind classify(float health, float maxHealth, boolean alive, boolean dying,
                                boolean removed, boolean presentInWorld) {
        if (!presentInWorld) {
            return removed || dying || health <= 0.0F ? Kind.KILLED : Kind.REMOVED;
        }
        if (health <= 0.0F && alive) return Kind.ZOMBIE_LIFE;
        if (health <= 0.0F && !alive && !removed) return Kind.ZOMBIE_LIFE;
        if (health > 0.0F && alive) return Kind.SURVIVED;
        return Kind.UNKNOWN;
    }
}
