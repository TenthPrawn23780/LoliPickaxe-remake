package com.anotherstar.lolipickaxe.compat;

import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.IChemicalHandler;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

/**
 * 通用机械气体（Mekanism 10.x 的 Chemical/Gas）传输。
 * 只有检测到 Mekanism 时才会加载本类，未安装时模组仍可单独运行。
 */
public final class MekanismGas {

    public static final Capability<IChemicalHandler<?, ?>> GAS_HANDLER =
            CapabilityManager.get(new CapabilityToken<>() {});

    private MekanismGas() {}

    @SuppressWarnings("unchecked")
    private static IChemicalHandler<Object, GasStack> handler(BlockEntity entity, Direction side) {
        return (IChemicalHandler<Object, GasStack>) (Object)
                entity.getCapability((Capability) GAS_HANDLER, side).orElse(null);
    }

    /** 从相邻方块抽取气体到物品 NBT；返回是否成功。 */
    public static boolean pull(BlockEntity neighbor, Direction side, net.minecraft.world.item.ItemStack loli) {
        IChemicalHandler<Object, GasStack> handler = handler(neighbor, side);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            GasStack stored = handler.getChemicalInTank(tank);
            if (stored.isEmpty()) continue;
            GasStack simulated = handler.extractChemical(tank, stored.getAmount(), Action.SIMULATE);
            if (simulated.isEmpty()) continue;
            long accepted = com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, simulated);
            if (accepted <= 0) continue;
            handler.extractChemical(tank, accepted, Action.EXECUTE);
            return true;
        }
        return false;
    }

    /** 把物品 NBT 里的气体推入相邻方块。 */
    public static boolean push(BlockEntity neighbor, Direction side, net.minecraft.world.item.ItemStack loli) {
        IChemicalHandler<Object, GasStack> handler = handler(neighbor, side);
        if (handler == null) return false;
        GasStack stored = com.anotherstar.lolipickaxe.storage.LoliGasStorage.extractAny(loli, 1000);
        if (stored.isEmpty()) return false;
        GasStack leftover = handler.insertChemical(stored, Action.EXECUTE);
        if (!leftover.isEmpty()) {
            com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, leftover);
        }
        return true;
    }
}
