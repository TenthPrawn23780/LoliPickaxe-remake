package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** 客户端兜底：每 tick 只计算一次「本地玩家是否受保护」，mixin 只读缓存。 */
public final class ClientDefenseEvents {

    private ClientDefenseEvents() {}

    /** Fabric 入口：在客户端初始化时调用。 */
    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ClientDefenseEvents::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) {
            VirtualEngine.clientRefresh(null, false);
            return;
        }
        boolean guarded = Protection.isProtectedExact(mc.player);
        VirtualEngine.clientRefresh(mc.player, guarded);
        if (!guarded) return;

        var max = mc.player.getAttribute(Attributes.MAX_HEALTH);
        if (max != null) {
            for (var modifier : java.util.List.copyOf(max.getModifiers())) max.removeModifier(modifier);
            if (max.getBaseValue() < 20.0D) max.setBaseValue(20.0D);
        }
        mc.player.deathTime = 0;
        mc.player.setHealth(Math.max(20.0F, mc.player.getMaxHealth()));
        mc.player.noPhysics = false;
        if (mc.player.getPose() != net.minecraft.world.entity.Pose.STANDING) {
            mc.player.setPose(net.minecraft.world.entity.Pose.STANDING);
        }
        if (mc.screen instanceof DeathScreen) mc.setScreen(null);
    }
}
