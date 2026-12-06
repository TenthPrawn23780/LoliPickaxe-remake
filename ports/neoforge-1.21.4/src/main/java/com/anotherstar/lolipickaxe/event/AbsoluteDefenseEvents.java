package com.anotherstar.lolipickaxe.event;

import com.anotherstar.lolipickaxe.combat.DefenseCore;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 绝对防御的 Forge 事件薄壳。
 * 全部逻辑在平台无关的 {@link DefenseCore} 里；这里只做事件翻译，不复制任何防御逻辑，
 * 保证「防御强度在所有版本完全一致」。
 */
@EventBusSubscriber(modid = com.anotherstar.lolipickaxe.api.Constants.MODID)
public final class AbsoluteDefenseEvents {

    private AbsoluteDefenseEvents() {}

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        DefenseCore.tick(event.getServer());
    }

    /** 被攻击/延迟 purge 后，记录需要核对的萝莉快照。 */
    public static void markRestore(ServerPlayer player) {
        DefenseCore.markRestore(player);
    }
}
