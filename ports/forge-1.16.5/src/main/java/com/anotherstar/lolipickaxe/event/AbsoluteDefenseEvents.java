package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DefenseCore;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 绝对防御的 1.16.5 事件薄壳。
 * 全部逻辑在平台无关的 {@link DefenseCore} 里，事件层只把 Forge 的服务端 tick
 * 翻译成对同一份核心的调用，保证「防御强度在所有版本完全一致」。
 */
@Mod.EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        DefenseCore.tick(server);
    }

    /** 被攻击/延迟 purge 后，记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayerEntity player) {
        DefenseCore.markRestore(player);
    }
}
