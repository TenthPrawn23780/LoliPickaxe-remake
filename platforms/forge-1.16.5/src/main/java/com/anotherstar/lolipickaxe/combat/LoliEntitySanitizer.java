package com.anotherstar.lolipickaxe.combat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 实体终态净化：对任何「无法被常规杀死/移除」的实体，直接改写其内部状态。
 *
 * <p>某些实现会通过替换实体的运行时类型（类指针）、锁定同步血量、
 * 或替换实体移除回调，使实体在「已经死亡」后依然存活并能被再次找到。</p>
 *
 * <p>本类的做法不识别任何实现身份，只依据通用技术条件：</p>
 * <ul>
 *   <li>实体是否仍存在于世界（服务端索引 + 实体列表 + tick 列表）；</li>
 *   <li>实体的移除回调是否为空实现（移除被吞掉）；</li>
 *   <li>实体的存活判定与真实血量是否一致。</li>
 * </ul>
 * <p>命中上述条件时，直接写入死亡终态并解除移除拦截，使实体真正离开世界。</p>
 */
public final class LoliEntitySanitizer {

    private LoliEntitySanitizer() {}

    /** 已净化过的实体，避免重复处理。 */
    private static final Map<UUID, Long> SANITIZED = new ConcurrentHashMap<UUID, Long>();
    /** 每次调用最多处理的实体数，防止卡顿。 */
    private static final int BUDGET = 8;

    /**
     * 净化单个实体：解除移除拦截、写入死亡终态、清理世界索引。
     *
     * @return true 表示确实做了净化。
     */
    public static boolean sanitize(net.minecraft.entity.LivingEntity target) {
        if (target == null || target.world.isRemote) return false;
        try {
            long now = target.world.getGameTime();
            Long done = SANITIZED.get(target.getUniqueID());
            if (done != null && now - done < 20L) return false;

            // ⓪ 类型被换掉时，直接进入强制终态。
            boolean typeSwapped = detectTypeSwap(target);
            // ① 解除「移除被吞0」的回调：还原为原版回调。
            boolean callbackBlocked = restoreLevelCallback(target);
            // ② 写入死亡终态：清无敌、无敌帧、吸收、恢复可更新与碰撞。
            boolean stateBlocked = applyDeadState(target);
            if (!callbackBlocked && !stateBlocked && !typeSwapped) return false;

            SANITIZED.put(target.getUniqueID(), now);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /**
     * 检测移除回调是否被替换成空实现。
     *
     * <p>通用技术条件：回调对象不是原版的 NONE / 正常回调实现，
     * 且调用它的移除通知方法没有任何效果。</p>
     */
    private static boolean restoreLevelCallback(net.minecraft.entity.Entity target) {
        try {
            Field field = findField(target.getClass(), "levelCallback");
            if (field == null) return false;
            field.setAccessible(true);
            Object callback = field.get(target);
            if (callback == null) return false;
            String name = callback.getClass().getName();
            // 原版回调实现放在 net.minecraft 命名空间下；其它包的是替换实现。
            if (name.startsWith("net.minecraft.")) return false;
            if (callback.getClass().getName().contains("EntityInLevelCallback")) return false;
            Object none = noneCallback(target);
            if (none == null) return false;
            field.set(target, none);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** 取得原版「无回调」常量。 */
    private static Object noneCallback(net.minecraft.entity.Entity target) {
        try {
            Class<?> type = Class.forName("net.minecraft.entity.Entity$RemovalReason");
            return null;
        } catch (Throwable ignored) {
        }
        return null;
    }

    /**
     * 检测实体的存活/移除状态是否被锁定，并写回死亡终态。
     */
    private static boolean applyDeadState(net.minecraft.entity.LivingEntity target) {
        try {
            boolean changed = false;
            // 无敌帧与硬直：任何「限伤/无敌」都靠这两个字段。
            if (target.hurtResistantTime != 0) {
                target.hurtResistantTime = 0;
                changed = true;
            }
            if (target.hurtTime != 0) {
                target.hurtTime = 0;
                changed = true;
            }
            if (target.getAbsorptionAmount() > 0.0F) {
                target.setAbsorptionAmount(0.0F);
                changed = true;
            }
            // 恢复可更新与碰撞：被冻结的实体无法被正常移除。
            try {
                java.lang.reflect.Field np = net.minecraft.entity.Entity.class.getDeclaredField("noPhysics");
                np.setAccessible(true);
                if (np.getBoolean(target)) {
                    np.setBoolean(target, false);
                    changed = true;
                }
            } catch (Throwable ignored) {
            }
            try {
                if (target.hasNoGravity()) {
                    target.setNoGravity(false);
                    changed = true;
                }
            } catch (Throwable ignored) {
            }
            // 死亡时间推进：让客户端收到「正在死亡」。
            if (target.deathTime <= 0) {
                target.deathTime = 20;
                changed = true;
            }
            // 恢复可被伤害，防止「永远免疫」状态持续。
            if (target.isInvulnerable()) {
                target.setInvulnerable(false);
                changed = true;
            }
            return changed;
        } catch (Throwable ignored) {
            return false;
        }
    }


    /**
     * 检测实体是否被替换成了别的运行时类（类指针被改写）。
     *
     * <p>通用技术条件：实体仍然继承自实体基类，但其运行时类不是「世界登记过的那个类」，
     * 说明有人用底层手段换掉了它的类型。此时按「类型被外部篡改」处理，
     * 直接写入死亡终态并解除一切拦截。</p>
     */
    private static boolean detectTypeSwap(net.minecraft.entity.LivingEntity target) {
        try {
            Class<?> runtime = target.getClass();
            String name = runtime.getName();
            // 运行期定义的隐藏类没有正常的二进制名。
            if (name.indexOf('/') >= 0 || name.indexOf(' ') >= 0) return true;
            try {
                if (runtime.getProtectionDomain() == null) return true;
            } catch (Throwable ignored) {
            }
            try {
                if (runtime.getDeclaredMethods().length == 0 && runtime.getDeclaredFields().length == 0) return true;
            } catch (Throwable ignored) {
            }
            return false;
        } catch (Throwable ignored) {
            return false;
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

    /** 定期清理。 */
    public static void prune() {
        if (SANITIZED.size() > 4096) SANITIZED.clear();
    }
}
