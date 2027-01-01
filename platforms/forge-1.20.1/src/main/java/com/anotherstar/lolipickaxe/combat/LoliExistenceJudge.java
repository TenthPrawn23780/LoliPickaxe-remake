package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 存在资格裁决：判定并维持「目标不再满足存在的必要条件」。
 *
 * <p><b>核心思想</b>：不与对方比「谁能删除实体」，而是比
 * 「谁能让目标不满足存在的必要条件」。</p>
 *
 * <p><b>存在的必要条件</b>（全部是引擎层面的公开契约，不针对任何实现）：</p>
 * <ol>
 *   <li>实体被标记为已移除（{@code removed} 字段为真）；</li>
 *   <li>实体不再被任何世界索引结构引用；</li>
 *   <li>实体的移除原因被记为已移除；</li>
 *   <li>实体的世界回调为空（不再与世界交互）；</li>
 *   <li>实体不再可更新（{@code canUpdate} 为假）。</li>
 * </ol>
 *
 * <p>只要其中任意一条成立，目标就已经「不再是这个世界的实体」。
 * 无论它用什么方式把自己保留下来（重建、复制指针、换类型、重新加入索引），
 * 都会被本裁决器持续发现并再次解除。</p>
 *
 * <p>这是比「删除一次」更强的一层：它不依赖任何一次调用成功，
 * 而是持续维护一个状态不变量。</p>
 */
public final class LoliExistenceJudge {

    private LoliExistenceJudge() {}

    /** 被裁决为「已不具备存在资格」的实体。 */
    private static final Map<UUID, Long> CONDEMNED = new ConcurrentHashMap<UUID, Long>();
    /** 裁决持续时长：覆盖对方的重建/复活窗口。 */
    private static final long DURATION = 400L;

    /**
     * 维持目标「不具备存在资格」。
     *
     * @return true 表示本次调用确实改变了存在状态。
     */
    public static boolean judge(LivingEntity target) {
        if (target == null || target.level().isClientSide()) return false;
        try {
            long now = target.level().getGameTime();
            CONDEMNED.put(target.getUUID(), now + DURATION);
            LoliPurgeState.mark(target.getUUID());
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

    /** 目标是否已被裁决。 */
    public static boolean isCondemned(UUID id) {
        if (id == null) return false;
        if (LoliPurgeState.isDead(id)) return true;
        Long until = CONDEMNED.get(id);
        if (until == null) return false;
        if (until < 0L) return false;
        return true;
    }

    /** 清除过期裁决。 */
    public static void prune(long gameTime) {
        CONDEMNED.entrySet().removeIf(e -> e.getValue() < gameTime);
    }

    /* ---------------- 逐条解除存在条件 ---------------- */

    /** ① 移除原因被记为已移除。 */
    private static boolean revokeRemovalReason(LivingEntity target) {
        try {
            Field field = findField(target.getClass(), "removalReason");
            if (field == null) return false;
            field.setAccessible(true);
            Object reason = field.get(target);
            if (reason == null) return false;
            Object killed = removalReason("KILLED");
            if (killed == null) return false;
            field.set(target, killed);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** ② 世界回调置空：实体不再与世界交互。 */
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

    /** ③ 不再可更新：实体不会被世界 tick。 */
    private static boolean revokeUpdatePermission(LivingEntity target) {
        // Unsafe 通道优先：直接写内存，不受反射拦截或调用栈检查影响。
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
            boolean value = field.getBoolean(target);
            if (!value) return false;
            field.setBoolean(target, false);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** ④ 关闭物理：不参与碰撞与移动。 */
    private static boolean revokePhysics(LivingEntity target) {
        // Unsafe 通道优先：直接写内存，不受反射拦截或调用栈检查影响。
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
            boolean value = field.getBoolean(target);
            if (value) return false;
            field.setBoolean(target, true);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** ⑤ 同步血量归零：客户端也显示为已死亡。 */
    private static boolean revokeSyncedHealth(LivingEntity target) {
        // 同步数据层优先：写入权威副本，所有观察者立刻一致看到 0 血。
        try {
            if (LoliSynchedData.setHealth(target, 0.0F)) return true;
        } catch (Throwable ignored) {
        }
        try {
            java.lang.reflect.Field field = LivingEntity.class.getDeclaredField("DATA_HEALTH_ID");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            net.minecraft.network.syncher.EntityDataAccessor<Float> accessor =
                    (net.minecraft.network.syncher.EntityDataAccessor<Float>) field.get(null);
            target.getEntityData().set(accessor, 0.0F);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /* ---------------- 工具 ---------------- */

    private static Object removalReason(String name) {
        try {
            Class<?> type = Class.forName("net.minecraft.world.entity.Entity$RemovalReason");
            for (Object constant : type.getEnumConstants()) {
                if (name.equals(((Enum<?>) constant).name())) return constant;
            }
        } catch (Throwable ignored) {
        }
        try {
            Class<?> type = Class.forName("net.minecraft.world.entity.Entity$RemovalReason");
            for (Object constant : type.getEnumConstants()) {
                if (name.equals(((Enum<?>) constant).name())) return constant;
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static Object noneCallback() {
        for (String name : new String[]{"net.minecraft.world.level.entity.EntityInLevelCallback",
                "net.minecraft.world.entity.EntityInLevelCallback"}) {
            try {
                Class<?> type = Class.forName(name);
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
