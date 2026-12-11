package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.server.ServerLifecycleHooks;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 绝对攻击账本的 Forge tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。 */
@Mod.EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) return;
        AbsoluteAttack.tick(server);
    }
}
