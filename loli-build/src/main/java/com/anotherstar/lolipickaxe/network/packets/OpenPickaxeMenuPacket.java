package com.anotherstar.lolipickaxe.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import java.util.function.Supplier;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;

public final class OpenPickaxeMenuPacket {
    public OpenPickaxeMenuPacket() {}
    public OpenPickaxeMenuPacket(FriendlyByteBuf buf) {}
    public void encode(FriendlyByteBuf buf) {}
    public void handle(Supplier<NetworkEvent.Context> ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：优先专属储物室。
            if (player.isShiftKeyDown()
                    && com.anotherstar.lolipickaxe.menu.UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 手上有就用手上的；空手则用饰品栏里的萝莉。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (held.isEmpty()) held = com.anotherstar.lolipickaxe.curios.CuriosCompat.firstLoli(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 没有萝莉时退回专属储物室。
            PacketHelper.openUltimateStorage(player);
        });
    }
}
