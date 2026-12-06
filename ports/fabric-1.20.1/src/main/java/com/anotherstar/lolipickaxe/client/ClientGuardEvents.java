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
 * 对应 Forge 的 client/ClientGuardEvents（Fabric 用 ClientTickEvents + setScreen mixin 适配）。
 */
public final class ClientGuardEvents {

    private ClientGuardEvents() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ClientGuardEvents::onClientTick);
    }

    /** 死亡界面拦截在 MinecraftMixin 的 setScreen 注入里调用本方法。 */
    public static boolean shouldBlockDeathScreen(DeathScreen screen) {
        return isHolder(Minecraft.getInstance().player);
    }

    private static void onClientTick(Minecraft mc) {
        Player player = mc.player;
        if (player != null && isHolder(player)) {
            // 死亡动画由 deathTime 驱动；持有者在客户端也不进入倒地姿态。
            player.deathTime = 0;
        }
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
