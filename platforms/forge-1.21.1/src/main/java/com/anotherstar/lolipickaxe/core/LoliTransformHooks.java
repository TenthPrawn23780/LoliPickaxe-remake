package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.world.entity.LivingEntity;

/** 自定义转换器注入的通用运行时钩子；不引用任何其他模组的类或名称。 */
public final class LoliTransformHooks {
    private LoliTransformHooks() {}

    public static boolean isCondemned(Object obj) {
        try {
            if (obj instanceof LivingEntity) {
                return AbsoluteAttack.isCondemned(((LivingEntity) obj).getUUID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static float maxHealth(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return living.getMaxHealth();
        } catch (Throwable ignored) {
        }
        return 0.0F;
    }

    public static float finalizeHealth(Object obj, float value) {
        if (isProtected(obj)) return maxHealth(obj);
        if (isCondemned(obj) || existenceRevoked(obj)) return 0.0F;
        return value;
    }

    public static boolean finalizeAlive(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    public static boolean finalizeDead(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    public static boolean finalizeRemoved(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    public static boolean finalizeInvulnerable(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    /**
     * 存在资格是否已被撤销。
     *
     * <p>用于让实体的所有读取路径一致地返回「已不存在」，
     * 而不是只有被攻击的那一条路径。</p>
     */
    public static boolean existenceRevoked(Object obj) {
        try {
            if (obj instanceof net.minecraft.world.entity.LivingEntity) {
                return com.anotherstar.lolipickaxe.combat.LoliExistenceJudge.isCondemned(
                        ((net.minecraft.world.entity.LivingEntity) obj).getUUID());
            }
        } catch (Throwable ignored) {
        }
        try {
            if (obj instanceof net.minecraft.entity.LivingEntity) {
                return com.anotherstar.lolipickaxe.combat.LoliExistenceJudge.isCondemned(
                        ((net.minecraft.entity.LivingEntity) obj).getUniqueID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isProtected(Object obj) {
        try {
            if (obj instanceof LivingEntity living) {
                return com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(living);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean allowRemove(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return LoliArbiter.allowRemove(living);
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowDie(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return LoliArbiter.allowDie(living);
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowSetHealth(Object obj, float health) {
        try {
            if (!(obj instanceof LivingEntity living)) return true;
            if (HealthGuard.isHealthWriteAllowed()) return true;
            // 实体萝莉由 tick/内部移除保护；允许其构造/恢复写入，外部写入会被 tick 立即修正。
            if (living instanceof LoliEntity) return true;
            return LoliArbiter.allowHealthWrite(living);
        } catch (Throwable ignored) {
            return true;
        }
    }
}
