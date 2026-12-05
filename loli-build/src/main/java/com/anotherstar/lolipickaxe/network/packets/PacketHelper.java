package com.anotherstar.lolipickaxe.network.packets;

import com.anotherstar.lolipickaxe.network.ModNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** 包类与 ModNetwork 之间的桥接，避免包类互相引用门面。 */
final class PacketHelper {
    private PacketHelper() {}
    static void work(Supplier<NetworkEvent.Context> ctx, Consumer<ServerPlayer> action) { ModNetwork.work(ctx, action); }
    static ItemStack handPickaxe(ServerPlayer player) { return ModNetwork.heldPickaxe(player); }
    static void openLoliStorage(ServerPlayer player, ItemStack stack) { ModNetwork.openLoliStorage(player, stack); }
    static void openUltimateStorage(ServerPlayer player) { ModNetwork.openUltimateStorage(player); }
}
