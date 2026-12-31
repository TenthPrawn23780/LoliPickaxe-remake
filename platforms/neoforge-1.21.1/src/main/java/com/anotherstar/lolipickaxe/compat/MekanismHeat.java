package com.anotherstar.lolipickaxe.compat;

import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Mekanism 热量空实现（Fabric 版）：未安装 Mekanism 时的安全降级。 */
public final class MekanismHeat {

    private MekanismHeat() {}

    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) { return false; }
    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) { return false; }
}
