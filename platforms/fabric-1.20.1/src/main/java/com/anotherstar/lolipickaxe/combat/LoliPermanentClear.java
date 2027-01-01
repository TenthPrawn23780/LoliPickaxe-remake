package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 指定目标永久清除：被本模组攻击过的生物，其 UUID 被永久记录，
 * 该 UUID 的任何实例都无法再进入世界。
 *
 * <p><b>特点</b>：</p>
 * <ul>
 *   <li><b>默认开启</b>，不可配置，没有时间限制（永久）；</li>
 *   <li>只针对<strong>被攻击过的具体目标</strong>（按 UUID），不影响同类的其它生物；</li>
 *   <li>不按实体类封杀，因此不会误伤其它模组的正常生物。</li>
 * </ul>
 *
 * <p>记录有容量上限（{@code MAX_RECORDS}），长期运行的服务器不会无限增长。</p>
 */
public final class LoliPermanentClear {

    private LoliPermanentClear() {}

    /** 永久记录：UUID -> 首次被攻击的游戏刻。 */
    private static final Map<UUID, Long> CLEARED = new ConcurrentHashMap<UUID, Long>();
    /** 永久记录的最大条数：长期服务器上不会无限增长。 */
    private static final int MAX_RECORDS = 4096;

    /**
     * 记录目标：其 UUID 从此永久无法进入世界。
     */
    public static void mark(LivingEntity target) {
        if (target == null) return;
        try {
            UUID id = target.getUUID();
            if (id == null) return;
            if (CLEARED.containsKey(id)) return;
            CLEARED.put(id, 0L);
            LoliPurgeState.mark(id);
            LoliEntityFloodGuard.track(target);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 目标是否已被永久清除登记。
     */
    public static boolean isCleared(LivingEntity target) {
        if (target == null) return false;
        try {
            return CLEARED.containsKey(target.getUUID()) || LoliPurgeState.isDead(target.getUUID());
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 目标是否已被永久清除登记（按 UUID）。
     */
    public static boolean isCleared(UUID id) {
        return id != null && (CLEARED.containsKey(id) || LoliPurgeState.isDead(id));
    }

    /**
     * 永久记录不会过期，但会有容量上限：
     * 超过上限时按插入顺序丢弃最早的一批，保持内存有界。
     */
    public static void prune(long gameTime) {
        if (CLEARED.size() <= MAX_RECORDS) return;
        int toRemove = CLEARED.size() - MAX_RECORDS;
        Iterator<Map.Entry<UUID, Long>> it = CLEARED.entrySet().iterator();
        while (it.hasNext() && toRemove-- > 0) {
            it.next();
            it.remove();
        }
    }
}
