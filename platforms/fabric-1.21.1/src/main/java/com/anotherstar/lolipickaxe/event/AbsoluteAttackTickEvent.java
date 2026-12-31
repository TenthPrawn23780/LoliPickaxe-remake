package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import com.anotherstar.lolipickaxe.bridge.SubscribeEvent;
import com.anotherstar.lolipickaxe.bridge.TickEvent;

/** 绝对攻击账本的 tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。 */
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {}

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        AbsoluteAttack.tick(event.server);
    }
}
