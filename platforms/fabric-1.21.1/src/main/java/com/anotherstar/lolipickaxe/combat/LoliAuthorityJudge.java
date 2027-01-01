package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * 权威判定层：攻击与防御共同依赖的、不可被目标自身重写的结果来源。
 *
 * <p>当目标重写 {@code getHealth} / {@code isAlive} / {@code hurt} / {@code die}
 * 来表达「我还活着」时，基于这些虚方法的判定都会被目标接管。
 * 本层只从<strong>不可被目标重写</strong>的来源读取：存在资格表、同步血量
 * （{@code EntityDataAccessor} 权威副本）、实体状态字段。</p>
 *
 * <p>该层同时服务于攻击（处决阶梯的观察依据）与防御（保护判定），
 * 依据的是引擎层面的公开数据契约，不识别任何实现的身份。</p>
 */
public final class LoliAuthorityJudge {

    private LoliAuthorityJudge() {}

    /** 权威存活判定。 */
    public static boolean isAlive(LivingEntity target) {
        if (target == null) return false;
        if (LoliExistenceJudge.isCondemned(uuid(target))) return false;
        if (LoliPermanentClear.isCleared(uuid(target))) return false;
        Float synced = syncedHealth(target);
        if (synced != null) return synced > 0.0F;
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

    /** 权威血量：优先同步血量（不可伪造），其次读原版 getter。 */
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

    /** 权威死亡判定。 */
    public static boolean isDead(LivingEntity target) {
        if (target == null) return true;
        if (LoliExistenceJudge.isCondemned(uuid(target))) return true;
        if (LoliPermanentClear.isCleared(uuid(target))) return true;
        return !isAlive(target);
    }

    /** 权威移除判定。 */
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

    private static Float syncedHealth(LivingEntity target) {
        try {
            return LoliSynchedData.health(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static UUID uuid(LivingEntity target) {
        try {
            return target.getUUID();
        } catch (Throwable ignored) {
            return null;
        }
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
