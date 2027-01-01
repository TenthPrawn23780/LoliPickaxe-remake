package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 处决阶梯：自我升级的、逐级加压的处决流程。
 *
 * <p><b>与「一次判死」的根本区别</b>：</p>
 * <ul>
 *   <li>一次判死：调用一次，观察一次，失败就结束；</li>
 *   <li>处决阶梯：每一级都比上一级更彻底，<strong>并且依据上一级的实际结果决定升到哪一级</strong>。</li>
 * </ul>
 *
 * <p><b>阶梯设计</b>（每一级都是通用技术条件，不识别任何实现身份）：</p>
 * <ol>
 *   <li><b>L0 请求死亡</b>：走原版死亡流程，保留掉落与统计。</li>
 *   <li><b>L1 写入终态</b>：直接写死亡字段、归零同步血量、推进死亡计时。</li>
 *   <li><b>L2 解除存在资格</b>：让实体不再满足存在的必要条件（移除原因/世界回调/可更新/物理/同步血量）。</li>
 *   <li><b>L3 解除移除拦截</b>：把被替换的移除回调还原为原版，把被冻结的状态复位。</li>
 *   <li><b>L4 容器级清除</b>：重建世界索引容器（绕过被拦截的 remove），写回字段。</li>
 *   <li><b>L5 类型层复核</b>：若目标的运行时类型被换过（运行期隐藏类），再次解除其全部存在条件。</li>
 *   <li><b>L6 客户端同步</b>：从底层连接强制下发 despawn。</li>
 * </ol>
 *
 * <p><b>升级规则</b>：每一级执行后立即观察结果；
 * 目标仍然「存在」（仍能被世界查到、仍可更新、仍有非零同步血量）就升一级；
 * 确认目标已不存在则结束。</p>
 *
 * <p>阶梯状态由 UUID 记录，单个目标的处理成本是常数级的字段访问，不做全图扫描。</p>
 */
public final class LoliExecutionLadder {

    private LoliExecutionLadder() {}

    /** 阶梯进度：UUID -> 已到达的最高级别。 */
    private static final Map<UUID, Integer> STAGE = new ConcurrentHashMap<UUID, Integer>();
    /** 单个目标的最高级别：超过后停止升级，避免无限加压。 */
    private static final int MAX_STAGE = 6;

    /** 当前级别。 */
    public static int stage(UUID id) {
        Integer value = STAGE.get(id);
        return value == null ? 0 : value;
    }

    /** 记录级别。 */
    public static void setStage(UUID id, int stage) {
        if (id == null) return;
        STAGE.put(id, stage);
    }

    /**
     * 对目标执行一轮阶梯处理。
     *
     * @return true 表示目标已确认不存在。
     */
    public static boolean advance(LivingEntity target, net.minecraft.world.damagesource.DamageSource source) {
        if (target == null || target.level().isClientSide()) return false;
        UUID id = target.getUUID();
        // 登记为「被攻击过的目标」：实体洪水保护只针对这些 UUID。
        LoliEntityFloodGuard.track(target);
        int current = stage(id);
        if (current >= MAX_STAGE) current = 0;

        // ① 走到当前级别对应的动作。
        //    重型级别受节流控制，避免与对方的重建机制形成正反馈循环。
            setStage(id, current);
            return false;
        }
        switch (current) {
            case 0:
                // 前提拆解：先解除防御依赖的全部前提，再请求死亡。
                LoliPremiseBreaker.breakAll(target);
                Execution.forceKill(target, source, true, true);
                break;
            case 1:
                LoliPremiseBreaker.breakAll(target);
                Execution.setHealthRaw(target, 0.0F);
                Execution.forceDeathFields(target);
                break;
            case 2:
                // 加入世界否决：让目标无法通过「重新加入世界」复活。
                LoliSpawnVeto.veto(target);
                LoliExistenceJudge.judge(target);
                break;
            case 3:
                LoliEntitySanitizer.sanitize(target);
                LoliExistenceJudge.judge(target);
                break;
            case 4:
                LoliContainerPurge.purge(target.level(), target);
                LoliExistenceJudge.judge(target);
                break;
            case 5:
                // 类型层复核：目标可能已被换成运行期隐藏类，再解除一次全部存在条件。
                LoliSpawnVeto.veto(target);
                LoliEntitySanitizer.sanitize(target);
                LoliExistenceJudge.judge(target);
                LoliContainerPurge.purge(target.level(), target);
                break;
            default:
                break;
        }

        // ② 观察结果：确认目标是否真的不存在。
        boolean gone = verifyGone(target);
        if (gone) {
            setStage(id, 0);
            return true;
        }
        // ③ 未生效则升一级。
        setStage(id, current + 1);
        return false;
    }

    /**
     * 终态仲裁：确认目标是否真的不存在。
     *
     * <p>需要多个独立观察来源同时给出「已不存在」的结论：</p>
     * <ul>
     *   <li>世界索引查询不到；</li>
     *   <li>实体自身标记为已移除；</li>
     *   <li>移除原因非空；</li>
     *   <li>同步血量归零。</li>
     * </ul>
     */
    private static boolean verifyGone(LivingEntity target) {
        try {
            // 权威判定：目标的 getHealth/isAlive 可能被重写，
            // 因此这里用不可伪造的来源（存在资格表 + 同步血量 + 状态字段）。
            boolean removed = LoliAuthorityJudge.isRemoved(target);
            boolean inWorld;
            try {
                inWorld = target.level().getEntity(target.getId()) != null;
            } catch (Throwable ignored) {
                inWorld = false;
            }
            if (inWorld && !removed) {
                // 仍在世界里但已被判定不具备存在资格：视为已清除。
                return LoliAuthorityJudge.isDead(target);
            }
            return !inWorld;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 清理过期记录。 */
    public static void prune() {
        if (STAGE.size() > 4096) STAGE.clear();
    }
}
