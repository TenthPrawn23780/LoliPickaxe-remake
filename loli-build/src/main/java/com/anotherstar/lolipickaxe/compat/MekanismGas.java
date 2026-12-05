package com.anotherstar.lolipickaxe.compat;

import mekanism.api.Action;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/** 通用机械气体（IGasHandler / GAS_HANDLER）传输。只有安装 Mekanism 时才加载。 */
public final class MekanismGas {

    private MekanismGas() {}

    private static IGasHandler handler(BlockEntity entity, Direction side) {
        return entity.getCapability(Capabilities.GAS_HANDLER, side).orElse(null);
    }

    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IGasHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            GasStack stored = handler.getChemicalInTank(tank);
            if (stored.isEmpty()) continue;
            GasStack simulated = handler.extractChemical(tank, Math.min(stored.getAmount(), amount), Action.SIMULATE);
            if (simulated.isEmpty()) continue;
            long accepted = com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, simulated);
            if (accepted <= 0L) continue;
            handler.extractChemical(tank, accepted, Action.EXECUTE);
            return true;
        }
        return false;
    }

    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IGasHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        GasStack stored = com.anotherstar.lolipickaxe.storage.LoliGasStorage.extractAny(loli, amount);
        if (stored.isEmpty()) return false;
        GasStack leftover = handler.insertChemical(stored, Action.EXECUTE);
        if (!leftover.isEmpty()) {
            com.anotherstar.lolipickaxe.storage.LoliGasStorage.insert(loli, leftover);
        }
        return true;
    }
}
