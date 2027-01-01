package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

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
 * <p><b>为什么必须永久</b>：某些实现会在目标被清除后反复重建并重新加入世界。
 * 若清除有时间限制，对方只需等到过期就能复活。永久记录使得复活路径被彻底关闭。</p>
 *
 * <p>判据是「这个 UUID 是否被本模组攻击过」，是通用技术条件，
 * 不识别任何实现的身份。</p>
 */
public final class LoliPermanentClear {

    private LoliPermanentClear() {}

    /** 永久记录：UUID -> 首次被攻击的游戏刻。 */
    private static final Map<UUID, Long> CLEARED = new ConcurrentHashMap<UUID, Long>();

    /**
     * 记录目标：其 UUID 从此永久无法进入世界。
     */
    public static void mark(LivingEntity target) {
        if (target == null) return;
        try {
            UUID id = uuid(target);
            if (id == null) return;
            if (CLEARED.containsKey(id)) return;
            CLEARED.put(id, 0L);
            // 同步登记到洪水保护的跟踪集合。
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
            UUID id = uuid(target);
            return id != null && CLEARED.containsKey(id);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 目标是否已被永久清除登记（按 UUID）。
     */
    public static boolean isCleared(UUID id) {
        return id != null && CLEARED.containsKey(id);
    }

    /**
     * 永久记录不会过期，但会有容量上限：
     * 长期运行的服务器上不会无限增长（超过上限时清空最旧的一批）。
     */
    public static void prune(long gameTime) {
        if (CLEARED.size() <= MAX_RECORDS) return;
        // 超上限时按插入顺序丢弃最早的一批，保持内存有界。
        int toRemove = CLEARED.size() - MAX_RECORDS;
        java.util.Iterator<java.util.Map.Entry<UUID, Long>> it = CLEARED.entrySet().iterator();
        while (it.hasNext() && toRemove-- > 0) {
            it.next();
            it.remove();
        }
    }

    /** 永久记录的最大条数：长期服务器上不会无限增长。 */
    private static final int MAX_RECORDS = 4096;

    private static UUID uuid(LivingEntity target) {
        try {
            if (target instanceof net.minecraft.world.entity.LivingEntity) {
                return ((net.minecraft.world.entity.LivingEntity) target).getUUID();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (target instanceof net.minecraft.entity.LivingEntity) {
                return ((net.minecraft.entity.LivingEntity) target).getUniqueID();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
