package com.anotherstar.lolipickaxe.combat;

import net.minecraft.world.entity.player.Player;

import java.util.UUID;

/**
 * 客户端读取层的 O(1) 缓存。
 *
 * <p>{@code Entity#isRemoved/getHealth/isAlive/isDeadOrDying} 在渲染与实体 tick 中
 * 每帧被调用成百上千次，绝不能在里面对背包做全量扫描。这里由客户端每 tick
 * 更新一次结果，mixin 只读一个布尔值。</p>
 */
public final class ClientGuard {

    private static volatile UUID localId;
    private static volatile boolean protectedLocal;

    private ClientGuard() {}

    public static void update(Player player, boolean isProtected) {
        if (player == null) {
            localId = null;
            protectedLocal = false;
            return;
        }
        localId = player.getUUID();
        protectedLocal = isProtected;
    }

    /** 只有“本地玩家且受保护”才返回 true；服务端恒为 false。 */
    public static boolean isProtectedLocal(Object entity) {
        if (!protectedLocal) return false;
        UUID id = localId;
        return id != null && entity instanceof Player player && id.equals(player.getUUID());
    }
}
