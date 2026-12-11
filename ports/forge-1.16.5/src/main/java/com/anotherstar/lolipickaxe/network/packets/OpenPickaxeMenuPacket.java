package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.api.PacketContext;
import com.anotherstar.lolipickaxe.curios.CuriosCompat;
import com.anotherstar.lolipickaxe.menu.UltimateStorageMenu;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;

/** 客户端请求打开萝莉储物室 / 终极专属储藏室。 */
public final class OpenPickaxeMenuPacket {

    public OpenPickaxeMenuPacket() {}

    public OpenPickaxeMenuPacket(PacketBuffer buf) {}

    public void encode(PacketBuffer buf) {}

    public void handle(PacketContext ctx) {
        PacketHelper.work(ctx, player -> {
            // 潜行：优先专属储物室。
            if (player.isShiftKeyDown() && UltimateStorageMenu.qualifies(player)) {
                PacketHelper.openUltimateStorage(player);
                return;
            }
            // 手上有就用手上的；空手则用饰品栏里的萝莉。
            ItemStack held = PacketHelper.handPickaxe(player);
            if (held.isEmpty()) held = PacketHelper.firstLoli(player);
            if (!held.isEmpty()) {
                PacketHelper.openLoliStorage(player, held);
                return;
            }
            // 没有萝莉时退回专属储物室。
            PacketHelper.openUltimateStorage(player);
        });
    }
}
