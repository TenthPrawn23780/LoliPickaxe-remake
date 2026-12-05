package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.event.HeldLoliEvents;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.glfw.GLFW;

/** 完全体左键：不依赖客户端准星是否选中实体，直接让服务端按视线结算。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientUltimateAttack {

    private ClientUltimateAttack() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 0 || event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        if (!hasUltimate(mc.player)) return;
        ModNetwork.sendUltimateAttack();
    }

    /** 左键被其他模组拦截/取消时，按住攻击键仍然持续发完全体攻击。 */
    @SubscribeEvent
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        if (!mc.options.keyAttack.isDown()) return;
        if ((mc.player.tickCount & 3) != 0) return;
        if (!hasUltimate(mc.player)) return;
        ModNetwork.sendUltimateAttack();
    }

    private static boolean hasUltimate(net.minecraft.world.entity.player.Player player) {
        for (var stack : HeldLoliEvents.findUsablePickaxes(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }
}
