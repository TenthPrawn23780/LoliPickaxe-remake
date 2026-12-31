package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.PacketBuffer;
import net.minecraft.item.ItemStack;

public final class OpenUltimateStoragePacket {
    public OpenUltimateStoragePacket() {}
    public OpenUltimateStoragePacket(PacketBuffer buf) {}
    public void encode(PacketBuffer buf) {}
    public void handle(com.anotherstar.lolipickaxe.api.PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：专属储物室；空手：优先背包/合成栏里的萝莉。
            if (player.isSneaking()) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            ItemStack loli = com.anotherstar.lolipickaxe.event.HeldLoliEvents.findPickaxe(player);
            if (!loli.isEmpty()) {
                PacketHelper.openLoliStorage(player, loli);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
