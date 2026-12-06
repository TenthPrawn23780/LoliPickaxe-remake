package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 客户端兜底：持有萝莉时死亡界面不应留下。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientDefenseEvents {

    private ClientDefenseEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || !(mc.screen instanceof DeathScreen)) return;
        if (HeldLoliEvents.findUsablePickaxes(mc.player).isEmpty()) return;
        mc.player.deathTime = 0;
        mc.player.setHealth(mc.player.getMaxHealth());
        mc.player.setPose(net.minecraft.world.entity.Pose.STANDING);
        mc.player.noPhysics = false;
        mc.setScreen(null);
    }
}
