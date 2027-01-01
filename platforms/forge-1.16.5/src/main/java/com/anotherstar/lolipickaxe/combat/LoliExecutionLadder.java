package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.LivingEntity;
import net.minecraft.util.DamageSource;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 处决阶梯（1.16.5）：自我升级的逐级加压处决流程。
 *
 * <p>每一级都比上一级更彻底，并且依据上一级的实际结果决定升到哪一级。
 * 依据的是通用技术条件，不识别任何实现身份。</p>
 */
public final class LoliExecutionLadder {

    private LoliExecutionLadder() {}

    private static final Map<UUID, Integer> STAGE = new ConcurrentHashMap<UUID, Integer>();
    private static final int MAX_STAGE = 6;

    public static int stage(UUID id) {
        Integer value = STAGE.get(id);
        return value == null ? 0 : value;
    }

    public static void setStage(UUID id, int stage) {
        if (id != null) STAGE.put(id, stage);
    }

    public static boolean advance(LivingEntity target, DamageSource source) {
        if (target == null || target.world.isRemote) return false;
        UUID id = target.getUniqueID();
        // 登记为「被攻击过的目标」：实体洪水保护只针对这些 UUID。
        LoliEntityFloodGuard.track(target);
        int current = stage(id);
        if (current >= MAX_STAGE) current = 0;

            setStage(id, current);
            return false;
        }
        switch (current) {
            case 0:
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
                LoliContainerPurge.purge(target.world, target);
                LoliExistenceJudge.judge(target);
                break;
            case 5:
                LoliSpawnVeto.veto(target);
                LoliEntitySanitizer.sanitize(target);
                LoliExistenceJudge.judge(target);
                LoliContainerPurge.purge(target.world, target);
                break;
            default:
                break;
        }

        boolean gone = verifyGone(target);
        if (gone) {
            setStage(id, 0);
            return true;
        }
        setStage(id, current + 1);
        return false;
    }

    private static boolean verifyGone(LivingEntity target) {
        try {
            // 权威判定：目标的 getHealth/isAlive 可能被重写，
            // 因此这里用不可伪造的来源（存在资格表 + 同步血量 + 状态字段）。
            boolean removed = LoliAuthorityJudge.isRemoved(target);
            boolean inWorld = findEntity(target) != null;
            if (inWorld && !removed) {
                // 仍在世界里但已被判定不具备存在资格：视为已清除。
                if (LoliAuthorityJudge.isDead(target)) return true;
                return false;
            }
            return !inWorld;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void prune() {
        if (STAGE.size() > 4096) STAGE.clear();
    }

    /** 兼容不同版本的实体查询：先按 UUID 查，再按 id 查。 */
    public static net.minecraft.entity.Entity findEntity(net.minecraft.entity.LivingEntity target) {
        Object world = target.world;
        if (world == null) return null;
        for (String name : new String[]{"getEntityByUuid", "getEntity"}) {
            try {
                for (java.lang.reflect.Method m : world.getClass().getMethods()) {
                    if (!m.getName().equals(name)) continue;
                    if (m.getParameterCount() != 1) continue;
                    Class<?> p = m.getParameterTypes()[0];
                    Object key;
                    if (p == java.util.UUID.class) key = target.getUniqueID();
                    else if (p == int.class) key = target.getEntityId();
                    else continue;
                    Object entity = m.invoke(world, key);
                    if (entity != null) return (net.minecraft.entity.Entity) entity;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
