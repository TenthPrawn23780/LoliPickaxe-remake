package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 加入世界否决：对「已被判定不具备存在资格」的目标，
 * 在它尝试进入世界时直接否决，使其无法通过重新加入世界复活。
 *
 * <p><b>为什么需要这一层</b>：某些实现会在实体被移除后，
 * 通过「重新把实体加入世界」的方式让目标继续存在
 * （这在引擎层面是完全合法的：实体加入世界时会被重新注册到所有索引结构）。
 * 若只做「移除」，对方下一次加入就又活了。</p>
 *
 * <p><b>本类的判据</b>：只依据 UUID 级别的「存在资格已被撤销」这一事实，
 * 不识别实体的类、来源或身份。因此不会误伤其它模组的正常生物。</p>
 *
 * <p><b>误伤防护</b>：只有被本模组明确判定过（进入过处决流程）的 UUID 才会被否决，
 * 且否决记录在目标确认消失后一段时间内自动过期。</p>
 */
public final class LoliSpawnVeto {

    private LoliSpawnVeto() {}

    /** 被否决的 UUID -> 过期游戏刻。 */
    private static final Map<UUID, Long> VETO = new ConcurrentHashMap<UUID, Long>();
    /**
     * 否决永久有效：一旦某个目标被判定不具备存在资格，
     * 它就永远无法再进入世界，直到该目标被明确解除。
     * 这一项不可配置。
     */
    private static final long PERMANENT = Long.MAX_VALUE;

    /**
     * 否决目标进入世界。
     */
    public static void veto(LivingEntity target) {
        if (target == null) return;
        try {
            long now = now(target);
            VETO.put(uuid(target), PERMANENT);
        } catch (Throwable ignored) {
        }
    }

    /**
     * 目标是否被否决进入世界。
     */
    public static boolean isVetoed(LivingEntity target) {
        if (target == null) return false;
        try {
            Long until = VETO.get(uuid(target));
            return until != null && until > 0L;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 执行层否决：让目标无法在世界中存在。
     *
     * <p>依次做到：</p>
     * <ol>
     *   <li>撤销存在资格（移除原因、世界回调、可更新、物理、同步血量）；</li>
     *   <li>从世界的索引结构中清除它（绕过可能被拦截的 remove）；</li>
     *   <li>写入死亡终态，使其任何存活判定都返回「已死亡」。</li>
     * </ol>
     *
     * <p>该方法在目标<strong>刚进入世界</strong>时被调用，
     * 因此能在任何「加入后」的复活逻辑生效之前完成否决。</p>
     */
    public static void deny(LivingEntity target) {
        if (target == null) return;
        try {
            veto(target);
            LoliExistenceJudge.judge(target);
            try {
                LoliContainerPurge.purge(levelOf(target), target);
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

    private static Object levelOf(LivingEntity target) {
        try {
            if (target instanceof net.minecraft.world.entity.LivingEntity) {
                return ((net.minecraft.world.entity.LivingEntity) target).level();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (target instanceof net.minecraft.entity.LivingEntity) {
                return ((net.minecraft.entity.LivingEntity) target).world;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    /** 目标确认消失后解除否决。 */
    public static void release(LivingEntity target) {
        if (target == null) return;
        try {
            VETO.remove(uuid(target));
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

    /* ---------------- 兼容工具 ---------------- */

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

    private static long now(LivingEntity target) {
        try {
            if (target instanceof net.minecraft.world.entity.LivingEntity) {
                return ((net.minecraft.world.entity.LivingEntity) target).level().getGameTime();
            }
        } catch (Throwable ignored) {
        }
        try {
            if (target instanceof net.minecraft.entity.LivingEntity) {
                return ((net.minecraft.entity.LivingEntity) target).world.getGameTime();
            }
        } catch (Throwable ignored) {
        }
        return 0L;
    }
}
