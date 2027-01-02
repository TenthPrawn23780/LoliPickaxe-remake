package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

/**
 * 同步数据层：直接读写实体的 {@code SynchedEntityData}（同步实体数据）。
 *
 * <p>生命值的权威副本在 {@code LivingEntity.DATA_HEALTH_ID} 对应的同步数据里；
 * 这里用直接调用（编译期映射，运行时自动对应 SRG 名），不依赖字符串反射。</p>
 */
public final class LoliSynchedData {

    private LoliSynchedData() {}

    /** 读取同步血量（权威副本）。 */
    public static Float health(LivingEntity target) {
        if (target == null) return null;
        try {
            Float shadow = LoliSyncShadow.health(target.getUUID());
            if (shadow != null) return shadow;
        } catch (Throwable ignored) {
        }
        try {
            return target.getEntityData().get(LivingEntity.DATA_HEALTH_ID);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 写入同步血量：立刻影响所有观察者（含客户端）。 */
    public static boolean setHealth(LivingEntity target, float value) {
        if (target == null) return false;
        try {
            target.getEntityData().set(LivingEntity.DATA_HEALTH_ID, value);
            try { LoliSyncShadow.setHealth(target.getUUID(), value); } catch (Throwable ignored) {}
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
