package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.combat.LoliExistenceJudge;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.world.entity.LivingEntity;

/** 自定义转换器注入的通用运行时钩子；不引用任何其他模组的类或名称。 */
public final class LoliTransformHooks {
    private LoliTransformHooks() {}

    /** 是否处于「击杀账本」中：目标已被判定必须死亡。 */
    public static boolean isCondemned(Object obj) {
        try {
            if (obj instanceof LivingEntity living) {
                return AbsoluteAttack.isCondemned(living.getUUID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 目标的最大生命。 */
    public static float maxHealth(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return living.getMaxHealth();
        } catch (Throwable ignored) {
        }
        return 0.0F;
    }

    /** 存在资格是否已被撤销。 */
    public static boolean existenceRevoked(Object obj) {
        try {
            if (obj instanceof LivingEntity living) {
                return LoliExistenceJudge.isCondemned(living.getUUID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 血量读出后的最终裁决。 */
    public static float finalizeHealth(Object obj, float value) {
        if (isProtected(obj)) return maxHealth(obj);
        if (isCondemned(obj) || existenceRevoked(obj)) return 0.0F;
        return value;
    }

    /** 存活判定的最终裁决。 */
    public static boolean finalizeAlive(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    /** 濒死判定的最终裁决。 */
    public static boolean finalizeDead(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    /** 移除判定的最终裁决。 */
    public static boolean finalizeRemoved(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    /** 无敌判定的最终裁决。 */
    public static boolean finalizeInvulnerable(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    /** 是否受保护。 */
    public static boolean isProtected(Object obj) {
        try {
            if (obj instanceof LivingEntity living) {
                return com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact(living);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    /** 是否允许移除。 */
    public static boolean allowRemove(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return LoliArbiter.allowRemove(living);
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** 是否允许死亡。 */
    public static boolean allowDie(Object obj) {
        try {
            if (obj instanceof LivingEntity living) return LoliArbiter.allowDie(living);
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** 是否允许写入血量。 */
    public static boolean allowSetHealth(Object obj, float health) {
        try {
            if (!(obj instanceof LivingEntity living)) return true;
            if (HealthGuard.isHealthWriteAllowed()) return true;
            if (living instanceof LoliEntity) return true;
            return LoliArbiter.allowHealthWrite(living);
        } catch (Throwable ignored) {
            return true;
        }
    }
}
