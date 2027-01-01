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
        int current = stage(id);
        if (current >= MAX_STAGE) current = 0;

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
            boolean removed = target.removed;
            boolean inWorld = false;
            try {
                inWorld = target.world.getEntityByUuid(target.getUniqueID()) != null;
            } catch (Throwable ignored) {
            }
            if (inWorld && !removed) return false;
            try {
                if (target.world.getEntityByUuid(target.getUniqueID()) != null) return false;
            } catch (Throwable ignored) {
            }
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static void prune() {
        if (STAGE.size() > 4096) STAGE.clear();
    }
}
