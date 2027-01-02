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
        if (HealthGuard.isRawRead()) return false;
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
            if (obj instanceof LivingEntity) {
                float max = ((LivingEntity) obj).getMaxHealth();
                if (Float.isFinite(max) && max >= 1.0F) return max;
            }
        } catch (Throwable ignored) {
        }
        return 20.0F;
    }

    /** 最大生命兜底：受保护实体被外部写入非法最大生命时回到 20。 */
    public static float finalizeMaxHealth(Object obj, float value) {
        if (!Float.isFinite(value) || value < 1.0F) {
            if (isProtected(obj)) return 20.0F;
        }
        return value;
    }

    public static float finalizeHealth(Object obj, float value) {
        if (HealthGuard.isRawRead()) return value;
        if (isProtected(obj)) {
            try {
                com.anotherstar.lolipickaxe.combat.LoliHealthSink.enforce((LivingEntity) obj);
            } catch (Throwable ignored) {
            }
            float max = maxHealth(obj);
            if (value != max) {
                com.anotherstar.lolipickaxe.combat.LoliLog.log("maskHealth",
                        "class=" + (obj == null ? "null" : obj.getClass().getName())
                                + " raw=" + value + " -> max=" + max);
            }
            return max;
        }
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
            if (obj instanceof net.minecraft.entity.LivingEntity) {
                return com.anotherstar.lolipickaxe.combat.LoliExistenceJudge.isCondemned(
                        ((net.minecraft.entity.LivingEntity) obj).getUniqueID());
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static boolean isProtected(Object obj) {
        if (HealthGuard.isRawRead()) return false;
        try {
            if (obj instanceof LivingEntity) {
                return com.anotherstar.lolipickaxe.combat.Protection.isProtectedExact((LivingEntity) obj);
            }
        } catch (Throwable t) {
            com.anotherstar.lolipickaxe.combat.LoliLog.log("isProtectedErr",
                    "class=" + (obj == null ? "null" : obj.getClass().getName()) + " err=" + t);
        }
        return false;
    }

    public static boolean allowRemove(Object obj) {
        try {
            if (obj instanceof LivingEntity) {
                LivingEntity living = (LivingEntity) obj;
                boolean allow = LoliArbiter.allowRemove(living);
                if (!allow) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.log("blockRemove",
                            "class=" + living.getClass().getName());
                }
                return allow;
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowDie(Object obj) {
        try {
            if (obj instanceof LivingEntity) {
                LivingEntity living = (LivingEntity) obj;
                boolean allow = LoliArbiter.allowDie(living);
                if (!allow) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.log("blockDie",
                            "class=" + living.getClass().getName());
                }
                return allow;
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    public static boolean allowSetHealth(Object obj, float health) {
        try {
            // 数学防护：拒绝 NaN/Infinity 写入血量（普通萝莉与氪金萝莉共用）。
            if (Float.isNaN(health) || Float.isInfinite(health)) {
                com.anotherstar.lolipickaxe.combat.LoliLog.log("badHealthWrite",
                        "class=" + (obj == null ? "null" : obj.getClass().getName())
                                + " value=" + health);
                return false;
            }
            if (!(obj instanceof LivingEntity)) return true;
            LivingEntity living = (LivingEntity) obj;
            if (HealthGuard.isHealthWriteAllowed()) return true;
            if (living instanceof LoliEntity) return true;
            boolean allow = LoliArbiter.allowHealthWrite(living);
            if (!allow) {
                com.anotherstar.lolipickaxe.combat.LoliLog.log("blockSetHealth",
                        "class=" + living.getClass().getName() + " health=" + health
                                + " protected=" + isProtected(living));
            }
            return allow;
        } catch (Throwable ignored) {
            return true;
        }
    }

    public static Object fixSynchedGet(Object data, Object accessor, Object value) {
        if (HealthGuard.isRawRead()) return value;
        try {
            if (!isHealthAccessor(accessor)) return value;
            Object owner = synchedOwner(data);
            if (owner instanceof LivingEntity) {
                LivingEntity living = (LivingEntity) owner;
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

    public static boolean allowSynchedSet(Object data, Object accessor, Object value) {
        try {
            if (!isHealthAccessor(accessor)) return true;
            Object owner = synchedOwner(data);
            if (owner instanceof LivingEntity) {
                LivingEntity living = (LivingEntity) owner;
                if (isProtected(living)) {
                    if (value instanceof Number && ((Number) value).floatValue() <= 0.0F) {
                        com.anotherstar.lolipickaxe.combat.LoliLog.log("blockSynchedSet",
                                "class=" + living.getClass().getName() + " value=" + value);
                        return false;
                    }
                }
                if (value instanceof Number && !Float.isFinite(((Number) value).floatValue())) {
                    com.anotherstar.lolipickaxe.combat.LoliLog.log("badSynchedSet",
                            "class=" + living.getClass().getName() + " value=" + value);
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
        for (String className : new String[]{"net.minecraft.entity.LivingEntity",
                "net.minecraft.world.entity.LivingEntity"}) {
            try {
                Class<?> living = Class.forName(className);
                for (String name : new String[]{"DATA_HEALTH_ID", "field_21132_I", "f_20961_"}) {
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

    private static Object synchedOwner(Object data) {
        if (data == null) return null;
        try {
            Class<?> entityType = null;
            for (String name : new String[]{"net.minecraft.entity.Entity", "net.minecraft.world.entity.Entity"}) {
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

    /**
     * 同步数据 DataItem.value 直写守卫：拦截绕过 setHealth/SynchedEntityData.set 的
     * 字段级写入（含 VarHandle / MethodHandle / 反射发现的写入路径）。
     */
    public static boolean allowDataItemSet(Object item, Object value) {
        try {
            if (HealthGuard.isHealthWriteAllowed()) return true;
            if (HealthGuard.isRawRead()) return true;
            Object owner = com.anotherstar.lolipickaxe.combat.LoliSynchedData.ownerOfDataItem(item);
            if (owner instanceof LivingEntity) {
                LivingEntity living = (LivingEntity) owner;
                if (isProtected(living)) {
                    float max = maxHealth(living);
                    if (value instanceof Number && ((Number) value).floatValue() < max) {
                        com.anotherstar.lolipickaxe.combat.LoliLog.log("blockDataItemSet",
                                "class=" + living.getClass().getName() + " value=" + value, 3000L);
                        return false;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return true;
    }

    /** 最高优先级运行时入口：ServerWorld.tick 头层，修正 server 引用为真实 MinecraftServer。 */
    public static void serverTickGuard(Object level) {
        try { com.anotherstar.lolipickaxe.combat.LoliReflect.clearFilters(); } catch (Throwable ignored) {}
        try { com.anotherstar.lolipickaxe.combat.LoliEventBusGuard.protectBus(); } catch (Throwable ignored) {}
        try { com.anotherstar.lolipickaxe.combat.LoliBytecodeWatchdog.tick(); } catch (Throwable ignored) {}
        net.minecraft.server.MinecraftServer server = null;
        long gameTime = 0L;
        try {
            if (level instanceof net.minecraft.server.MinecraftServer) {
                net.minecraft.server.MinecraftServer ms = (net.minecraft.server.MinecraftServer) level;
                server = ms; gameTime = ms.getTickCounter();
            } else if (level instanceof net.minecraft.world.World) {
                net.minecraft.world.World w = (net.minecraft.world.World) level;
                gameTime = w.getGameTime();
                try { server = (net.minecraft.server.MinecraftServer) w.getClass()
                        .getMethod("getMinecraftServer").invoke(w); } catch (Throwable ignored) {}
            }
        } catch (Throwable ignored) {}
        try { com.anotherstar.lolipickaxe.combat.LoliRuntime.tick(gameTime); } catch (Throwable ignored) {}
        try { com.anotherstar.lolipickaxe.combat.DefenseCore.tick(server); } catch (Throwable ignored) {}
    }
}
