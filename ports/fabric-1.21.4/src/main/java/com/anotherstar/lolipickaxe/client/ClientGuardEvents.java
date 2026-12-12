package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.item.LoliPickaxeItem;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * 氪金萝莉持有者：客户端禁止死亡界面和死亡动画。
 *
 * <p>Fabric 没有 Forge 的 ScreenEvent.Opening / RenderLivingEvent，
 * 改为每 tick 检查并强制退出死亡界面、清零死亡动画计时。</p>
 */
public final class ClientGuardEvents {

    private ClientGuardEvents() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientGuardEvents::tick);
    }

    private static void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (!isHolder(mc.player)) return;
        // 死亡动画由 deathTime 驱动；持有者在客户端也不进入倒地姿态。
        mc.player.deathTime = 0;
        if (mc.screen instanceof DeathScreen) mc.setScreen(null);
    }

    public static boolean isHolder(Player player) {
        if (player == null) return false;
        if (player.getMainHandItem().getItem() instanceof LoliPickaxeItem) return true;
        if (player.getOffhandItem().getItem() instanceof LoliPickaxeItem) return true;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof LoliPickaxeItem) return true;
        }
        for (ItemStack stack : CuriosCompat.stacks(player)) {
            if (stack.getItem() instanceof LoliPickaxeItem) return true;
        }
        return false;
    }
}
