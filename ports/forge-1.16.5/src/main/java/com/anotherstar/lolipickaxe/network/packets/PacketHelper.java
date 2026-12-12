package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.item.ItemStack;

import java.util.function.Consumer;

/** 包类与 ModNetwork 之间的桥接，避免包类互相引用门面。 */
final class PacketHelper {
    private PacketHelper() {}
    static void work(com.anotherstar.lolipickaxe.api.PacketContext ctx, Consumer<ServerPlayerEntity> action) {
        ModNetwork.work(ctx, action);
    }
    static ItemStack handPickaxe(ServerPlayerEntity player) { return ModNetwork.heldPickaxe(player); }
    static void openLoliStorage(ServerPlayerEntity player, ItemStack stack) { ModNetwork.openLoliStorage(player, stack); }
    static void openUltimateStorage(ServerPlayerEntity player) { ModNetwork.openUltimateStorage(player); }
}
