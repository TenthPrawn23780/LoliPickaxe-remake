package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 功能压制兜底。
 *
 * <p>当目标确实无法被消灭（独立生命、无尽复活、拒绝移除）时，胜负条件不再是「杀死」，
 * 而是「让对方无法继续影响己方」。本类记录被压制目标的状态，
 * 由服务端在伤害来源检查与交互层读取。</p>
 *
 * <p>依据的是通用的「攻击资格」概念，不识别任何模组身份。</p>
 */
public final class LoliSuppression {

    private LoliSuppression() {}

    private static final Map<UUID, Long> SUPPRESSED = new ConcurrentHashMap<UUID, Long>();
    /** 压制持续时长：与攻击任务同量级，避免永久占用。 */
    private static final long DURATION = 200L;

    private LoliSuppression() {}

    /** 标记目标被压制。 */
    public static void suppress(UUID id, long gameTime) {
        if (id == null) return;
        SUPPRESSED.put(id, gameTime + DURATION);
    }

    /** 是否仍处于压制状态。 */
    public static boolean isSuppressed(UUID id, long gameTime) {
        if (id == null) return false;
        Long until = SUPPRESSED.get(id);
        if (until == null) return false;
        if (gameTime > until) {
            SUPPRESSED.remove(id);
            return false;
        }
        return true;
    }

    /** 解除压制。 */
    public static void release(UUID id) {
        if (id != null) SUPPRESSED.remove(id);
    }

    /** 定期清理。 */
    public static void prune(long gameTime) {
        if (SUPPRESSED.isEmpty()) return;
        SUPPRESSED.entrySet().removeIf(entry -> entry.getValue() < gameTime);
    }
}
