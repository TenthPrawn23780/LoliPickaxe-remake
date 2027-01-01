package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 加入世界否决：对「已被判定不具备存在资格」的目标，
 * 在它尝试进入世界时直接否决，使其无法通过重新加入世界复活。
 *
 * <p><b>本类的判据</b>：只依据 UUID 级别的「存在资格已被撤销」这一事实，
 * 不识别实体的类、来源或身份。因此不会误伤其它模组的正常生物。</p>
 *
 * <p><b>误伤防护</b>：只有被本模组明确判定过（进入过处决流程）的 UUID 才会被否决。</p>
 */
public final class LoliSpawnVeto {

    private LoliSpawnVeto() {}

    /** 被否决的 UUID。 */
    private static final Map<UUID, Long> VETO = new ConcurrentHashMap<UUID, Long>();
    /** 否决记录长期有效（不可配置）。 */
    private static final long PERMANENT = Long.MAX_VALUE;

    /** 否决目标进入世界。 */
    public static void veto(LivingEntity target) {
        if (target == null) return;
        try {
            UUID id = target.getUUID();
            if (id != null) VETO.put(id, PERMANENT);
        } catch (Throwable ignored) {
        }
    }

    /** 目标是否被否决进入世界。 */
    public static boolean isVetoed(LivingEntity target) {
        if (target == null) return false;
        try {
            UUID id = target.getUUID();
            return id != null && VETO.containsKey(id);
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 执行层否决：让目标无法在世界中存在。
     *
     * <p>在目标<strong>刚进入世界</strong>时调用，因此能在任何「加入后」的复活逻辑生效之前完成否决。</p>
     */
    public static void deny(LivingEntity target) {
        if (target == null) return;
        try {
            veto(target);
            LoliExistenceJudge.judge(target);
            try {
                Object level = target.level();
                if (level != null) LoliContainerPurge.purge(level, target);
            } catch (Throwable ignored) {
            }
            try {
                LoliEntitySanitizer.sanitize(target);
            } catch (Throwable ignored) {
            }
            try {
                LoliExistenceJudge.judge(target);
            } catch (Throwable ignored) {
            }
        } catch (Throwable ignored) {
        }
    }

    /** 目标确认消失后解除否决。 */
    public static void release(LivingEntity target) {
        if (target == null) return;
        try {
            VETO.remove(target.getUUID());
        } catch (Throwable ignored) {
        }
    }

    /**
     * 定期清理：否决记录本身长期有效，但会设置容量上限，
     * 避免在长期运行的服务器上无限增长。
     */
    public static void prune(long gameTime) {
        if (VETO.size() > 4096) VETO.clear();
    }
}
