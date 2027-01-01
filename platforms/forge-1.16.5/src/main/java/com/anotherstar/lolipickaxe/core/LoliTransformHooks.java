package com.anotherstar.lolipickaxe.core;

import com.anotherstar.lolipickaxe.combat.HealthGuard;
import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.entity.LivingEntity;

/** 自定义转换器注入的通用运行时钩子；不引用任何其他模组的类或名称。 */
public final class LoliTransformHooks {
    private LoliTransformHooks() {}

    public static boolean isCondemned(Object obj) {
        try {
            if (obj instanceof LivingEntity) {
                return AbsoluteAttack.isCondemned(((LivingEntity) obj).getUniqueID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static float maxHealth(Object obj) {
        try {
            if (obj instanceof LivingEntity) return ((LivingEntity) obj).getMaxHealth();
        } catch (Throwable ignored) {
        }
        return 0.0F;
    }

    public static float finalizeHealth(Object obj, float value) {
        if (isProtected(obj)) return maxHealth(obj);
        if (isCondemned(obj)) return 0.0F;
        return value;
    }

    public static boolean finalizeAlive(Object obj, boolean value) {
        if (isCondemned(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    public static boolean finalizeDead(Object obj, boolean value) {
        if (isCondemned(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    public static boolean finalizeRemoved(Object obj, boolean value) {
        if (isCondemned(obj)) return true;
        if (isProtected(obj)) return false;
        return value;
    }

    public static boolean finalizeInvulnerable(Object obj, boolean value) {
        if (isCondemned(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    public static boolean isProtected(Object obj) {
        try {
            if (obj instanceof LivingEntity) {
                return com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact((LivingEntity) obj);
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean allowRemove(Object obj) {
        try {
            if (obj instanceof LivingEntity) return LoliArbiter.allowRemove((LivingEntity) obj);
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowDie(Object obj) {
        try {
            if (obj instanceof LivingEntity) return LoliArbiter.allowDie((LivingEntity) obj);
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowSetHealth(Object obj, float health) {
        try {
            if (!(obj instanceof LivingEntity)) return true;
            LivingEntity living = (LivingEntity) obj;
            if (HealthGuard.isHealthWriteAllowed()) return true;
            if (living instanceof LoliEntity) return true;
            return LoliArbiter.allowHealthWrite(living);
        } catch (Throwable ignored) {
            return true;
        }
    }
}
