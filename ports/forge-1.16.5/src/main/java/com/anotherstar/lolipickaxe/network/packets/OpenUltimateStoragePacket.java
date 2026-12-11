package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** 客户端请求打开终极专属储藏室 / 饰品栏萝莉的储物室。 */
public final class OpenUltimateStoragePacket {

    public OpenUltimateStoragePacket() {}

    public OpenUltimateStoragePacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：专属储物室；空手：优先饰品栏里的萝莉。
            if (player.isShiftKeyDown()) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            ItemStack curio = PacketHelper.firstLoli(player);
            if (!curio.isEmpty()) {
                PacketHelper.openLoliStorage(player, curio);
                return;
            }
            PacketHelper.openUltimateStorage(player);
        });
    }
}
