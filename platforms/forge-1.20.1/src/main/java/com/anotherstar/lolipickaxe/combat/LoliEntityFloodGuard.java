package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 实体洪水保护：当同一个 UUID 在短时间内被反复加入世界时，
 * 说明存在「无限重建」的正反馈循环，这会拖垮服务器。
 *
 * <p><b>本类的职责</b>：只做世界健康保护——一旦检测到同一 UUID 在极短时间内
 * 被反复重建，就立刻把当前实例从所有索引中清除，阻断累积。
 * 它<strong>不限制正常攻击频率</strong>，只针对「重建风暴」。</p>
 *
 * <p><b>范围</b>：只监控被本模组攻击过的 UUID（{@link #track} 登记），
 * 未跟踪的实体一律放行，因此不会影响其它模组的正常生物。</p>
 */
public final class LoliEntityFloodGuard {

    private LoliEntityFloodGuard() {}

    /** 窗口内同一 UUID 的最大加入次数。 */
    private static final int MAX_JOINS_PER_WINDOW = 12;
    /** 窗口长度（游戏刻）。 */
    private static final long WINDOW = 60L;

    private static final class Record {
        int joins;
        long windowStart;
    }

    private static final Map<UUID, Record> RECORDS = new ConcurrentHashMap<UUID, Record>();
    /** 被本模组攻击过的目标 UUID：只有这些才会被监控。 */
    private static final Set<UUID> TRACKED = ConcurrentHashMap.newKeySet();
    private static final AtomicLong SUPPRESSED = new AtomicLong();

    public static long suppressedCount() {
        return SUPPRESSED.get();
    }

    /**
     * 把目标纳入跟踪：只有被本模组攻击过的实体才会被监控。
     */
    public static void track(LivingEntity entity) {
        if (entity == null) return;
        try {
            UUID id = entity.getUUID();
            if (id != null) TRACKED.add(id);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 实体加入世界时调用。
     *
     * @return true 表示检测到重建风暴，该实例应被立刻清除。
     */
    public static boolean onJoin(LivingEntity entity, long gameTime) {
        if (entity == null) return false;
        try {
            UUID id = entity.getUUID();
            if (id == null) return false;
            // 未被跟踪的实体直接放行。
            if (!TRACKED.contains(id)) return false;
            Record record = RECORDS.computeIfAbsent(id, k -> new Record());
            boolean storm;
            synchronized (record) {
                if (gameTime - record.windowStart > WINDOW) {
                    record.windowStart = gameTime;
                    record.joins = 0;
                }
                record.joins++;
                storm = record.joins > MAX_JOINS_PER_WINDOW;
            }
            if (storm) {
                SUPPRESSED.incrementAndGet();
                try {
                    Object level = entity.level();
                    if (level != null) LoliContainerPurge.purge(level, entity);
                } catch (Throwable ignored) {
                }
            }
            return storm;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 记录清理。 */
    public static void prune(long gameTime) {
        if (RECORDS.size() > 4096) RECORDS.clear();
    }
}
