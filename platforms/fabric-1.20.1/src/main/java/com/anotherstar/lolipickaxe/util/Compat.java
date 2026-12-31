package com.anotherstar.lolipickaxe.util;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 加载器差异的极小兼容层（业务代码共用）：
 * Forge 在 Player/Entity 上额外提供了 reviveCaps() 与 getPersistentData()，
 * Fabric 没有，因此用反射探测；不存在时用等价的静态表兜底，行为保持一致。
 */
public final class Compat {

    private static final Map<UUID, CompoundTag> PERSISTENT_FALLBACK = new ConcurrentHashMap<>();

    private Compat() {}

    /** 死亡取消后恢复玩家能力（Forge 有，Fabric 无则忽略）。 */
    public static void reviveCaps(Player player) {
        if (player == null) return;
        try {
            Method method = player.getClass().getMethod("reviveCaps");
            method.invoke(player);
        } catch (Throwable ignored) {
            // Fabric：没有能力系统，无需恢复。
        }
    }

    /** 缓存 getPersistentData 的查找结果：不存在时记 null，避免每 tick 都做一次 getMethod。 */
    private static volatile Method persistentDataMethod;
    private static volatile boolean persistentDataChecked;

    private static Method persistentDataMethod() {
        if (!persistentDataChecked) {
            synchronized (Compat.class) {
                if (!persistentDataChecked) {
                    try {
                        persistentDataMethod = net.minecraft.world.entity.Entity.class.getMethod("getPersistentData");
                    } catch (Throwable ignored) {
                        persistentDataMethod = null;
                    }
                    persistentDataChecked = true;
                }
            }
        }
        return persistentDataMethod;
    }

    /** 玩家持久 NBT（Forge 有；Fabric 用按 UUID 的静态表，语义一致）。 */
    public static CompoundTag persistentData(net.minecraft.world.entity.Entity player) {
        if (player == null) return new CompoundTag();
        Method method = persistentDataMethod();
        if (method != null) {
            try {
                Object value = method.invoke(player);
                if (value instanceof CompoundTag tag) return tag;
            } catch (Throwable ignored) {
                // Fabric：回退到静态表。
            }
        }
        return PERSISTENT_FALLBACK.computeIfAbsent(player.getUUID(), id -> new CompoundTag());
    }
}
