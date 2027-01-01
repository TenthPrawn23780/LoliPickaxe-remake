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
