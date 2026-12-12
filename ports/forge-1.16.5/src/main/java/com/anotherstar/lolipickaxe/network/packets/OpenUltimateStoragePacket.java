package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenUltimateStoragePacket {
    public OpenUltimateStoragePacket() {}
    public OpenUltimateStoragePacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：专属储物室；空手：优先饰品栏里的萝莉。
            if (player.isShiftKeyDown()) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            ItemStack curio = com.anotherstar.lolipickaxe.curios.CuriosCompat.firstLoli(player);
            if (!curio.isEmpty()) {
                PacketHelper.openLoliStorage(player, curio);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
