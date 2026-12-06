package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** 绝对攻击账本的 Forge tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。 */
@EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        AbsoluteAttack.tick(event.getServer());
    }
}
