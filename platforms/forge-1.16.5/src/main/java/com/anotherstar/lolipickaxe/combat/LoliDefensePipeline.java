package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.LivingEntity;

/**
 * 统一防御流水线（1.16.5）：只用直接 API 修复权威状态（血量、死亡字段、移除标志、无敌），
 * 不再逐 tick 反射扫描字段，避免卡顿与反射名失效。
 */
public final class LoliDefensePipeline {

    private LoliDefensePipeline() {}

    /** 服务端每 tick 防御流水线。 */
    public static void tick(Object entity) {
        if (!(entity instanceof LivingEntity)) return;
        LivingEntity living = (LivingEntity) entity;
        try {
            float max = living.getMaxHealth();
            if (!Float.isFinite(max) || max < 1.0F) max = 20.0F;
            float raw = Execution.readHealthRaw(living);
            if (!Float.isFinite(raw) || Math.abs(raw - max) > 0.01F) {
                LoliLog.log("pipelineTick", "class=" + living.getClass().getName() + " raw=" + raw + " max=" + max);
                Execution.setHealthRaw(living, max);
            }
            living.deathTime = 0;
            living.hurtTime = 0;
            if (living.removed) Execution.clearRemoved(living);
            living.setInvulnerable(true);
        } catch (Throwable ignored) {
        }
    }

    /** 客户端每帧防御流水线。 */
    public static void frame(Object entity) {
        if (!(entity instanceof LivingEntity)) return;
        LivingEntity living = (LivingEntity) entity;
        try {
            float max = living.getMaxHealth();
            if (!Float.isFinite(max) || max < 1.0F) max = 20.0F;
            float raw = Execution.readHealthRaw(living);
            if (!Float.isFinite(raw) || raw <= 0.0F) {
                boolean previous = HealthGuard.beginHealthWrite();
                try {
                    living.setHealth(max);
                } catch (Throwable ignored) {
                } finally {
                    HealthGuard.endHealthWrite(previous);
                }
                try { LoliSynchedData.setHealth(living, max); } catch (Throwable ignored) {}
            }
            living.deathTime = 0;
            living.hurtTime = 0;
        } catch (Throwable ignored) {
        }
    }
}
