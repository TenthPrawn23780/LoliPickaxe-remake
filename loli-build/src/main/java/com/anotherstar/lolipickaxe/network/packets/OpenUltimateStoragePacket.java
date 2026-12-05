package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenUltimateStoragePacket {
    public OpenUltimateStoragePacket() {}
    public OpenUltimateStoragePacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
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
