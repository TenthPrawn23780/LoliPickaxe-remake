package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;

public final class OpenPickaxeMenuPacket {
    public OpenPickaxeMenuPacket() {}
    public OpenPickaxeMenuPacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：优先专属储物室。
            if (player.isSneaking()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 手上有就用手上的；空手则用背包/合成栏里的萝莉。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (held.isEmpty()) held = com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxe(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 没有萝莉时退回专属储物室。
            PacketHelper.openUltimateStorage(player);
        });
    }
}
