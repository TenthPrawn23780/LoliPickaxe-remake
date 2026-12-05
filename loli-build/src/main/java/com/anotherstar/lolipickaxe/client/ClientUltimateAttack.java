package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.LoliPickaxe;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

/** 完全体左键：只对主手氪金萝莉 + 当前准星选中的实体发送。 */
@Mod.EventBusSubscriber(modid = LoliPickaxe.MODID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientUltimateAttack {

    private ClientUltimateAttack() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST, receiveCanceled = true)
    public static void onMouse(InputEvent.MouseButton.Pre event) {
        if (event.getButton() != 0 || event.getAction() != GLFW.GLFW_PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.screen != null) return;
        // 只认主手氪金萝莉；背包/饰品/光标里的不触发。
        if (!(mc.player.getMainHandItem().getItem() instanceof LoliPickaxeItem)) return;
        // 只打客户端准星当前选中的实体，不再做服务端 64 格锥体。
        if (!(mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult hit)) return;
        ModNetwork.sendUltimateAttack(hit.getEntity().getId());
    }

}
