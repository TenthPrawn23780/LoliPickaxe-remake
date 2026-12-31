package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenPickaxeMenuPacket {
    public OpenPickaxeMenuPacket() {}
    public OpenPickaxeMenuPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行不是必须的：潜行时优先开专属储物室。
            if (player.isShiftKeyDown()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 主手/副手持着萝莉就开它自己的储物室。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 空手：直接开专属储物室，不要求潜行。
            if (com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 还没解锁专属储物室时，退回背包里那把萝莉的储物室。
            ItemStack carried = com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxe(player);
            if (!carried.isEmpty()) {
                PacketHelper.openLoliStorage(player, carried);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
