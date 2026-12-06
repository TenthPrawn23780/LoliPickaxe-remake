package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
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
        boolean hasLoli = false;
        for (var stack : HeldLoliEvents.findUsablePickaxes(mc.player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) { hasLoli = true; break; }
        }
        if (!hasLoli) return;
        mc.player.deathTime = 0;
        mc.setScreen(null);
    }
}
