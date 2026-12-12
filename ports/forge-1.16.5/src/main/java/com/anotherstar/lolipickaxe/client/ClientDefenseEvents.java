package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.combat.VirtualEngine;
import com.anotherstar.lolipickaxe.combat.Protection;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screen.DeathScreen;
import net.minecraft.entity.ai.attributes.Attributes;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraft.entity.ai.attributes.ModifiableAttributeInstance;
import net.minecraft.entity.ai.attributes.AttributeModifier;

/** 客户端兜底：每 tick 只计算一次“本地玩家是否受保护”，mixin 只读缓存。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientDefenseEvents {

    private ClientDefenseEvents() {}

    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            VirtualEngine.clientRefresh(null, false);
            return;
        }
        boolean guarded = Protection.isProtectedExact(mc.player);
        VirtualEngine.clientRefresh(mc.player, guarded);
        if (!guarded) return;

        ModifiableAttributeInstance max = mc.player.getAttribute(Attributes.MAX_HEALTH);
        if (max != null) {
            for (AttributeModifier modifier : new java.util.ArrayList<>(max.getModifierListCopy())) max.removeModifier(modifier);
            if (max.getBaseValue() < 20.0D) max.setBaseValue(20.0D);
        }
        mc.player.deathTime = 0;
        mc.player.setHealth(Math.max(20.0F, mc.player.getMaxHealth()));
        mc.player.noClip = false;
        if (mc.player.getPose() != net.minecraft.entity.Pose.STANDING) {
            mc.player.setPose(net.minecraft.entity.Pose.STANDING);
        }
        if (mc.currentScreen instanceof DeathScreen) mc.displayGuiScreen(null);
    }
}
