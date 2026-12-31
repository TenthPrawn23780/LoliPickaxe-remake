package com.anotherstar.lolipickaxe.compat;

import mekanism.api.heat.IHeatHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** 通用机械热量（HEAT_HANDLER）传输。只有安装 Mekanism 时才加载。 */
public final class MekanismHeat {

    private MekanismHeat() {}

    private static IHeatHandler handler(BlockEntity entity, Direction side) {
        return entity.getCapability(Capabilities.HEAT_HANDLER, side).orElse(null);
    }

    /** 从相邻方块吸收热量到萝莉 NBT。 */
    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IHeatHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.insert(loli, amount);
        if (moved <= 0.0D) return false;
        handler.handleHeat(-moved);
        return true;
    }

    /** 把萝莉 NBT 的热量推入相邻方块。 */
    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IHeatHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        double moved = com.anotherstar.lolipickaxe.storage.LoliHeatStorage.extract(loli, amount);
        if (moved <= 0.0D) return false;
        handler.handleHeat(moved);
        return true;
    }
}
