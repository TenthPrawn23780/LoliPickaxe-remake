package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** 客户端兜底：持有萝莉时清除被外部强制写入的死亡/空血状态。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientDefenseEvents {

    private ClientDefenseEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (HeldLoliEvents.findUsablePickaxes(mc.player).isEmpty()) return;

        var max = mc.player.getAttribute(Attributes.MAX_HEALTH);
        if (max != null) {
            for (var modifier : java.util.List.copyOf(max.getModifiers())) max.removeModifier(modifier);
            if (max.getBaseValue() < 20.0D) max.setBaseValue(20.0D);
            if (max.getValue() < 20.0D) max.setBaseValue(20.0D);
        }
        mc.player.deathTime = 0;
        mc.player.setHealth(Math.max(20.0F, mc.player.getMaxHealth()));
        mc.player.noPhysics = false;
        mc.player.setPose(net.minecraft.world.entity.Pose.STANDING);
        if (mc.screen instanceof DeathScreen) mc.setScreen(null);
    }
}
