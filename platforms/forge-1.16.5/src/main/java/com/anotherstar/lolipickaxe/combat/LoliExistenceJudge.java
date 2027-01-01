package com.anotherstar.lolipickaxe.combat;

import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;

import java.lang.reflect.Field;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 存在资格裁决（1.16.5）：判定并维持「目标不再满足存在的必要条件」。
 *
 * <p>存在的必要条件全部是引擎层面的公开契约：
 * 已被标记移除、不再被世界索引引用、移除原因已记、
 * 世界回调为空、不再可更新、不参与物理、同步血量归零。</p>
 *
 * <p>不识别任何实现的身份，也不引用其它模组的类。</p>
 */
public final class LoliExistenceJudge {

    private LoliExistenceJudge() {}

    private static final Map<UUID, Long> CONDEMNED = new ConcurrentHashMap<UUID, Long>();
    private static final long DURATION = 400L;

    public static boolean judge(LivingEntity target) {
        if (target == null || target.world.isRemote) return false;
        try {
            long now = target.world.getGameTime();
            CONDEMNED.put(target.getUniqueID(), now + DURATION);
            LoliPurgeState.mark(target.getUniqueID());
            boolean changed = false;
            changed |= revokeRemovalReason(target);
            changed |= revokeWorldCallback(target);
            changed |= revokeUpdatePermission(target);
            changed |= revokePhysics(target);
            changed |= revokeSyncedHealth(target);
            return changed;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean isCondemned(UUID id) {
        return id != null && (CONDEMNED.containsKey(id) || LoliPurgeState.isDead(id));
    }

    public static void prune(long gameTime) {
        CONDEMNED.entrySet().removeIf(e -> e.getValue() < gameTime);
    }

    private static boolean revokeRemovalReason(LivingEntity target) {
        try {
            Field field = findField(target.getClass(), "removalReason");
            if (field == null) return false;
            field.setAccessible(true);
            if (field.get(target) == null) return false;
            Object killed = removalReason("KILLED");
            if (killed == null) return false;
            field.set(target, killed);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean revokeWorldCallback(LivingEntity target) {
        try {
            Field field = findField(target.getClass(), "levelCallback");
            if (field == null) return false;
            field.setAccessible(true);
            Object current = field.get(target);
            Object none = noneCallback();
            if (none == null || current == none) return false;
            field.set(target, none);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean revokeUpdatePermission(LivingEntity target) {
        // JNI 通道优先：不受反射拦截影响。
        try {
            if (com.anotherstar.lolipickaxe.core.LoliUnsafe.available()) {
                java.lang.reflect.Field f = findField(target.getClass(), "canUpdate");
                if (f != null && com.anotherstar.lolipickaxe.core.LoliUnsafe.putBoolean(target, f, false)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Field field = findField(target.getClass(), "canUpdate");
            if (field == null) return false;
            field.setAccessible(true);
            if (!field.getBoolean(target)) return false;
            field.setBoolean(target, false);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean revokePhysics(LivingEntity target) {
        // JNI 通道优先：不受反射拦截影响。
        try {
            if (com.anotherstar.lolipickaxe.core.LoliUnsafe.available()) {
                java.lang.reflect.Field f = findField(target.getClass(), "noPhysics");
                if (f != null && com.anotherstar.lolipickaxe.core.LoliUnsafe.putBoolean(target, f, true)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        try {
            Field field = findField(target.getClass(), "noPhysics");
            if (field == null) return false;
            field.setAccessible(true);
            if (field.getBoolean(target)) return false;
            field.setBoolean(target, true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean revokeSyncedHealth(LivingEntity target) {
        // 同步数据层优先：写入权威副本，所有观察者立刻一致看到 0 血。
        try {
            if (LoliSynchedData.setHealth(target, 0.0F)) return true;
        } catch (Throwable ignored) {
        }
        try {
            Field field = LivingEntity.class.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.network.datasync.DataParameter<Float> accessor =
                    (net.minecraft.network.datasync.DataParameter<Float>) field.get(null);
            target.getDataManager().set(accessor, 0.0F);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static Object removalReason(String name) {
        try {
            Class<?> type = Class.forName("net.minecraft.entity.Entity$RemovalReason");
            for (Object constant : type.getEnumConstants()) {
                if (name.equals(((Enum<?>) constant).name())) return constant;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Object noneCallback() {
        try {
            Class<?> type = Class.forName("net.minecraft.entity.EntityInLevelCallback");
            try {
                Field none = type.getField("NONE");
                return none.get(null);
            } catch (Throwable ignored) {
                Field none = type.getDeclaredField("NONE");
                none.setAccessible(true);
                return none.get(null);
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
