package com.anotherstar.lolipickaxe.compat;

import mekanism.api.Action;
import mekanism.api.chemical.ChemicalStack;
import mekanism.api.chemical.IChemicalHandler;
import mekanism.api.chemical.gas.GasStack;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

/**
 * 通用机械气体（Mekanism 10.x 的 Chemical/Gas）传输。
 * 只有检测到 Mekanism 时才会加载本类，未安装时模组仍可单独运行。
 */
public final class MekanismGas {

    private static final Capability<IChemicalHandler<?, ?>> GAS_HANDLER =
            CapabilityManager.get(new CapabilityToken<>() {});

    private MekanismGas() {}

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static IChemicalHandler handler(BlockEntity entity, Direction side) {
        Capability raw = GAS_HANDLER;
        return (IChemicalHandler) entity.getCapability(raw, side).orElse(null);
    }

    /** 从相邻方块抽取气体到萝莉 NBT。 */
    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IChemicalHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            ChemicalStack stored = handler.getChemicalInTank(tank);
            if (stored == null || stored.isEmpty()) continue;
            ChemicalStack simulated = handler.extractChemical(tank, Math.min(stored.getAmount(), amount), Action.SIMULATE);
            if (simulated == null || simulated.isEmpty()) continue;
            long accepted = com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, (GasStack) simulated);
            if (accepted <= 0L) continue;
            handler.extractChemical(tank, accepted, Action.EXECUTE);
            return true;
        }
        return false;
    }

    /** 把萝莉 NBT 里的气体推入相邻方块。 */
    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IChemicalHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        GasStack stored = com.anotherstar.lolipickaxe.storage.LoliGasStorage.extractAny(loli, amount);
        if (stored.isEmpty()) return false;
        ChemicalStack leftover = handler.insertChemical(stored, Action.EXECUTE);
        if (leftover != null && !leftover.isEmpty()) {
            com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, (GasStack) leftover);
        }
        return true;
    }
}
