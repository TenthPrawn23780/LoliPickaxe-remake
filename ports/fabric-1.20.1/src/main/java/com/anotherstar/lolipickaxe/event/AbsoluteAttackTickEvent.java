package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.AbsoluteAttack;
import net.minecraft.server.MinecraftServer;

/**
 * 绝对攻击账本的 Fabric tick 入口；核心逻辑在共享层 AbsoluteAttack.tick(server)。
 *
 * <p>Fabric 没有 Forge 的 {@code TickEvent.ServerTickEvent}，本类由
 * {@link CommonEvents#init()} 里的 {@code ServerTickEvents.END_SERVER_TICK} 回调直接调用，
 * 语义与 Forge 版的 {@code Phase.END} 一致。</p>
 */
public final class AbsoluteAttackTickEvent {

    private AbsoluteAttackTickEvent() {}

    public static void onServerTick(MinecraftServer server) {
        if (server == null) return;
        AbsoluteAttack.tick(server);
    }
}
