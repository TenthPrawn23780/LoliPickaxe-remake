package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraftforge.event.TickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 绝对攻击账本的 Forge tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。 */
@EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        AbsoluteAttack.tick(event.getServer());
    }
}
