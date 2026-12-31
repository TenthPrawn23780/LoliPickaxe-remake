package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DefenseCore;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * 绝对防御的 Forge 事件薄壳。
 * 全部逻辑在平台无关的 {@link DefenseCore} 里，其它 loader 直接调用同一份核心，
 * 保证「防御强度在所有版本完全一致」。
 */
@Mod.EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        DefenseCore.tick(net.minecraftforge.fml.server.ServerLifecycleHooks.getCurrentServer());
    }

    /** 被攻击/延迟 purge 后，记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayerEntity player) {
        DefenseCore.markRestore(player);
    }
}
