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
        if (HealthGuard.isRawRead()) return false;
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
    public static boolean finalizeCanUpdate(Object obj, boolean value) {
        if (isCondemned(obj) || existenceRevoked(obj)) return false;
        if (isProtected(obj)) return true;
        return value;
    }

    public static boolean finalizeFireImmune(Object obj, boolean value) {
        if (isProtected(obj)) return true;
        return value;
    }

    public static boolean existenceRevoked(Object obj) {
        if (HealthGuard.isRawRead()) return false;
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
        if (HealthGuard.isRawRead()) return value;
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
        if (HealthGuard.isRawRead()) return false;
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
            // 数学防护：拒绝 NaN/Infinity 写入血量（普通萝莉与氪金萝莉共用）。
            if (Float.isNaN(health) || Float.isInfinite(health)) return false;
            if (!(obj instanceof LivingEntity living)) return true;
            if (HealthGuard.isHealthWriteAllowed()) return true;
            if (living instanceof LoliEntity) return true;
            return LoliArbiter.allowHealthWrite(living);
        } catch (Throwable ignored) {
            return true;
        }
    }

    /**
     * 同步数据层：读取生命值时修正。
     *
     * <p>受保护实体永远读到有效生命值；已被判定不具备存在资格的实体永远读到 0。
     * 这一层覆盖的是 {@code SynchedEntityData} 这条网络同步路径，
     * 因此即使目标重写了 {@code getHealth} 也无法伪造同步数据。</p>
     */
    public static Object fixSynchedGet(Object data, Object accessor, Object value) {
        if (HealthGuard.isRawRead()) return value;
        try {
            if (!isHealthAccessor(accessor)) return value;
            Object owner = synchedOwner(data);
            if (owner instanceof LivingEntity living) {
                if (isProtected(living)) {
                    float max = maxHealth(living);
                    if (value instanceof Number && ((Number) value).floatValue() > 0.0F) return value;
                    return Float.valueOf(max);
                }
                if (isCondemned(living) || existenceRevoked(living)) {
                    return Float.valueOf(0.0F);
                }
            }
        } catch (Throwable ignored) {
        }
        return value;
    }

    /**
     * 同步数据层：写入生命值时拦截。
     *
     * <p>受保护实体的生命值不允许被同步成 0 或负数；
     * 已被判定不具备存在资格的实体则允许写入 0，让客户端一致显示死亡。</p>
     */
    public static boolean allowSynchedSet(Object data, Object accessor, Object value) {
        try {
            if (!isHealthAccessor(accessor)) return true;
            Object owner = synchedOwner(data);
            if (owner instanceof LivingEntity living) {
                if (isProtected(living)) {
                    if (value instanceof Number && ((Number) value).floatValue() <= 0.0F) return false;
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    private static volatile Object HEALTH_ACCESSOR;
    private static volatile boolean HEALTH_ACCESSOR_LOOKED_UP;

    private static Object healthAccessor() {
        if (HEALTH_ACCESSOR_LOOKED_UP) return HEALTH_ACCESSOR;
        HEALTH_ACCESSOR_LOOKED_UP = true;
        for (String className : new String[]{"net.minecraft.world.entity.LivingEntity",
                "net.minecraft.entity.LivingEntity"}) {
            try {
                Class<?> living = Class.forName(className);
                for (String name : new String[]{"DATA_HEALTH_ID", "f_20961_", "field_21132_I"}) {
                    try {
                        java.lang.reflect.Field f = living.getDeclaredField(name);
                        f.setAccessible(true);
                        Object v = f.get(null);
                        if (v != null) {
                            HEALTH_ACCESSOR = v;
                            return v;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    private static boolean isHealthAccessor(Object accessor) {
        if (accessor == null) return false;
        Object health = healthAccessor();
        return health != null && health == accessor;
    }

    /** 找到 SynchedEntityData 持有的实体对象（按字段类型查找，不依赖字段名）。 */
    private static Object synchedOwner(Object data) {
        if (data == null) return null;
        try {
            Class<?> entityType = null;
            for (String name : new String[]{"net.minecraft.world.entity.Entity", "net.minecraft.entity.Entity"}) {
                try {
                    entityType = Class.forName(name);
                    break;
                } catch (Throwable ignored) {
                }
            }
            if (entityType == null) return null;
            for (java.lang.reflect.Field f : data.getClass().getDeclaredFields()) {
                if (java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                if (!entityType.isAssignableFrom(f.getType())) continue;
                f.setAccessible(true);
                Object v = f.get(data);
                if (v != null) return v;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }
}
