package com.anotherstar.lolipickaxe.combat;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;

/**
 * 同步数据层：直接读写实体的 {@code SynchedEntityData}（同步实体数据）。
 *
 * <p>生命值的权威副本在 {@code LivingEntity.DATA_HEALTH_ID} 对应的同步数据里。
 * 字段本身是 private，因此按名称（官方名 + SRG 名）反射取得 accessor，
 * 再通过编译期映射的 {@code getEntityData()} 直接读写，不依赖方法名字符串。</p>
 */
public final class LoliSynchedData {

    private LoliSynchedData() {}

    private static volatile EntityDataAccessor<Float> ACCESSOR;
    private static volatile boolean ACCESSOR_LOOKED_UP;

    @SuppressWarnings("unchecked")
    private static EntityDataAccessor<Float> accessor() {
        if (ACCESSOR_LOOKED_UP) return ACCESSOR;
        ACCESSOR_LOOKED_UP = true;
        for (String name : new String[]{"DATA_HEALTH_ID", "f_20961_", "field_21132_I"}) {
            try {
                Field f = LivingEntity.class.getDeclaredField(name);
                f.setAccessible(true);
                Object v = f.get(null);
                if (v instanceof EntityDataAccessor) {
                    ACCESSOR = (EntityDataAccessor<Float>) v;
                    return ACCESSOR;
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 读取同步血量（权威副本）。 */
    public static Float health(LivingEntity target) {
        if (target == null) return null;
        try {
            Float shadow = LoliSyncShadow.health(target.getUUID());
            if (shadow != null) return shadow;
        } catch (Throwable ignored) {
        }
        try {
            EntityDataAccessor<Float> acc = accessor();
            if (acc == null) return null;
            return target.getEntityData().get(acc);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 写入同步血量：立刻影响所有观察者（含客户端）。 */
    public static boolean setHealth(LivingEntity target, float value) {
        if (target == null) return false;
        try {
            EntityDataAccessor<Float> acc = accessor();
            if (acc == null) return false;
            target.getEntityData().set(acc, value);
            try { LoliSyncShadow.setHealth(target.getUUID(), value); } catch (Throwable ignored) {}
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
