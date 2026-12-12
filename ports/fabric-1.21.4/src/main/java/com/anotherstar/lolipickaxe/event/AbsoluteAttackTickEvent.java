package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;

/** 绝对攻击账本的 Fabric tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。 */
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {}

    /** 在 Fabric 通用入口注册。 */
    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(AbsoluteAttack::tick);
    }
}
