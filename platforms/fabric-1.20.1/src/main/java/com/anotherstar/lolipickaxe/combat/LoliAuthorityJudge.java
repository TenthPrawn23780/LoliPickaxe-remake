package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 权威判定层：攻击与防御共同依赖的、不可被目标自身重写的结果来源。
 *
 * <p><b>要解决的问题</b>：当目标通过重写 {@code getHealth} / {@code isAlive} /
 * {@code hurt} / {@code die} 来表达「我还活着」时，基于这些虚方法的任何判定
 * 都会被目标自己的实现接管。</p>
 *
 * <p><b>本层的做法</b>：所有关键结果都从<strong>不可被目标重写的来源</strong>读取：</p>
 * <ul>
 *   <li><b>存在资格</b>：来自本模组维护的裁决表（UUID 级），与目标的方法无关；</li>
 *   <li><b>同步血量</b>：来自实体数据同步器（{@code EntityDataAccessor}），
 *       这是网络同步的权威副本，目标无法通过重写 getter 来伪造；</li>
 *   <li><b>移除状态</b>：来自实体自身的状态字段，而非任何可重写的判定方法。</li>
 * </ul>
 *
 * <p>因此：<strong>即使目标把 {@code getHealth} 永久改成 20、把 {@code isAlive} 改成 true，
 * 权威判定层依然会看到真实状态。</strong></p>
 *
 * <p>该层同时服务于攻击（处决阶梯的观察依据）与防御（保护判定），
 * 依据的是引擎层面的公开数据契约，不识别任何实现的身份。</p>
 */
public final class LoliAuthorityJudge {

    private LoliAuthorityJudge() {}

    /** 权威存活判定：目标是否应当被视为仍然存在。 */
    public static boolean isAlive(LivingEntity target) {
        if (target == null) return false;
        // ① 存在资格被撤销 → 判定为已死。
        if (LoliExistenceJudge.isCondemned(uuid(target))) return false;
        if (LoliPermanentClear.isCleared(uuid(target))) return false;
        // ② 同步血量：网络同步的权威副本，目标无法伪造。
        Float synced = syncedHealth(target);
        if (synced != null) return synced > 0.0F;
        // ③ 退回状态字段。
        try {
            if (target.isRemoved()) return false;
        } catch (Throwable ignored) {
        }
        try {
            return target.getHealth() > 0.0F;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 权威血量：优先读取同步血量（不可伪造），其次读原版 getter。
     */
    public static float health(LivingEntity target) {
        if (target == null) return 0.0F;
        Float synced = syncedHealth(target);
        if (synced != null) return synced;
        try {
            return target.getHealth();
        } catch (Throwable ignored) {
            return 0.0F;
        }
    }

    /**
     * 权威死亡判定：目标是否应当被视为已死亡。
     */
    public static boolean isDead(LivingEntity target) {
        if (target == null) return true;
        if (LoliExistenceJudge.isCondemned(uuid(target))) return true;
        if (LoliPermanentClear.isCleared(uuid(target))) return true;
        return !isAlive(target);
    }

    /**
     * 权威移除判定：目标是否已被标记为移除。
     */
    public static boolean isRemoved(LivingEntity target) {
        if (target == null) return true;
        try {
            if (target.isRemoved()) return true;
        } catch (Throwable ignored) {
        }
        try {
            Field field = findField(target.getClass(), "removed");
            if (field != null) {
                field.setAccessible(true);
                return field.getBoolean(target);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /**
     * 读取实体的同步血量。
     *
     * <p>{@code EntityDataAccessor} 指向的是网络同步的权威副本，
     * 目标只能改写 getter，改不了这份数据。</p>
     */
    private static Float syncedHealth(LivingEntity target) {
        // 同步数据层统一处理现代版与 1.16.5 的差异。
        Float value = LoliSynchedData.health(target);
        if (value != null) return value;
        try {
            Class<?> living = Class.forName("net.minecraft.world.entity.LivingEntity");
            Field field = living.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.network.syncher.EntityDataAccessor<Float> accessor =
                    (net.minecraft.network.syncher.EntityDataAccessor<Float>) field.get(null);
            return target.getEntityData().get(accessor);
        } catch (Throwable ignored) {
        }
        try {
            Class<?> living = Class.forName("net.minecraft.entity.LivingEntity");
            Field field = living.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.network.datasync.DataParameter<Float> accessor =
                    (net.minecraft.network.datasync.DataParameter<Float>) field.get(null);
            return target.getDataManager().get(accessor);
        } catch (Throwable ignored) {
        }
        return null;
    }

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

    private static Field findField(Class<?> type, String name) {
        for (Class<?> c = type; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (Throwable ignored) {
            }
        }
        return null;
    }
}
