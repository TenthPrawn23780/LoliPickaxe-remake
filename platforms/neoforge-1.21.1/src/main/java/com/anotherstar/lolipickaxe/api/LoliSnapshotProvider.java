package com.anotherstar.lolipickaxe.api;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** 受保护玩家身上的萝莉快照提供者；由平台层实现（共享防御核心不依赖 event 包）。 */
public interface LoliSnapshotProvider {

    List<ItemStack> findPickaxes(ServerPlayer player);
}
