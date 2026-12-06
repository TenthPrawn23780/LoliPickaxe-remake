package com.anotherstar.lolipickaxe.combat;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 服务端“谁受保护”的线程安全快照。
 *
 * <p>网络包过滤运行在 Netty/服务器线程上，绝不能在里面对背包、饰品或实体做扫描。
 * 这里由服务器 tick 每帧刷新一次，包过滤只读一个布尔值。</p>
 */
public final class ServerGuardCache {

    private static final Map<UUID, Boolean> PROTECTED = new ConcurrentHashMap<>();

    private ServerGuardCache() {}

    public static void put(UUID id, boolean value) {
        if (id == null) return;
        if (value) PROTECTED.put(id, Boolean.TRUE);
        else PROTECTED.remove(id);
    }

    public static boolean isProtected(UUID id) {
        return id != null && PROTECTED.containsKey(id);
    }
}
