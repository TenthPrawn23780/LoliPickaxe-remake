package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;
import com.anotherstar.lolipickaxe.combat.DefenseCore;
import net.minecraft.server.level.ServerPlayer;

/**
 * 绝对防御每 tick 兜底的 Fabric 事件适配层。
 *
 * <p>真正的防御强度逻辑在平台无关的 {@link DefenseCore} 中，与本工程其它平台共用同一份代码。
 * 本类只负责把 Fabric 的 END_SERVER_TICK 回调转换成一次 {@code DefenseCore.tick} 调用。</p>
 */
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {}

    @SubscribeEvent(priority = com.anotherstar.lolipickaxe.bridge.EventPriority.HIGHEST)
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        DefenseCore.tick(event.server);
    }

    /** 被攻击后记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayer player) {
        DefenseCore.markRestore(player);
    }

    /** 注册到 Fabric END_SERVER_TICK，经 EventBus 分发。 */
    public static void register() {
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.END_SERVER_TICK.register(server ->
                com.anotherstar.lolipickaxe.bridge.EventBus.post(
                        new TickEvent.ServerTickEvent(TickEvent.Phase.END, server)));
        com.anotherstar.lolipickaxe.bridge.EventBus.register(AbsoluteDefenseEvents.class);
    }
}
