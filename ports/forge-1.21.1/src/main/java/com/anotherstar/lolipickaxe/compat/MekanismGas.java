package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.storage.LoliGasStorage;
import mekanism.api.Action;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.Gas;
import mekanism.api.chemical.gas.GasStack;
import mekanism.api.chemical.gas.IGasHandler;
import mekanism.common.capabilities.Capabilities;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.math.BigInteger;

/**
 * 通用机械气体（IGasHandler / GAS_HANDLER）传输。只有安装 Mekanism 时才加载。
 * <p>
 * 这是全工程**唯一**允许出现 Mekanism 气体类型的地方：储物室侧（storage/LoliGasStorage）
 * 只存「注册名 + 数量」的纯数据，GasStack / 注册表查询都在这里转换，避免未安装通用机械时
 * 解析到 Mekanism 类抛 NoClassDefFoundError。
 */
public final class MekanismGas {

    private MekanismGas() {}

    private static IGasHandler handler(BlockEntity entity, Direction side) {
        return entity.getCapability(Capabilities.GAS_HANDLER, side).orElse(null);
    }

    /** 注册名 -> Gas；找不到或是空气体时返回 null。所有 Mekanism 注册表查询都集中在这里。 */
    private static Gas byKey(String gasId) {
        if (gasId == null || gasId.isEmpty()) return null;
        ResourceLocation id = ResourceLocation.tryParse(gasId);
        if (id == null) return null;
        Gas gas = MekanismAPI.gasRegistry().getValue(id);
        return gas == null || gas == MekanismAPI.EMPTY_GAS ? null : gas;
    }

    /** BigInteger 数量 -> long（饱和），避免溢出成负数。 */
    private static long clampAmount(BigInteger amount) {
        if (amount == null || amount.signum() <= 0) return 0L;
        return amount.min(BigInteger.valueOf(Long.MAX_VALUE)).longValue();
    }

    public static boolean pull(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IGasHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        for (int tank = 0; tank < handler.getTanks(); tank++) {
            GasStack stored = handler.getChemicalInTank(tank);
            if (stored.isEmpty()) continue;
            GasStack simulated = handler.extractChemical(tank, Math.min(stored.getAmount(), amount), Action.SIMULATE);
            if (simulated.isEmpty()) continue;
            String gasId = simulated.getTypeRegistryName().toString();
            long accepted = LoliGasStorage.insert(loli, gasId, simulated.getAmount());
            if (accepted <= 0L) continue;
            // 只按实际存入量抽取；如果实际抽到的更少，把差额退回储物室，避免凭空生成气体。
            GasStack drained = handler.extractChemical(tank, accepted, Action.EXECUTE);
            long actual = drained == null || drained.isEmpty() ? 0L : drained.getAmount();
            if (actual < accepted) {
                LoliGasStorage.extract(loli, gasId, accepted - actual);
            }
            return true;
        }
        return false;
    }

    public static boolean push(BlockEntity neighbor, Direction side, ItemStack loli, int amount) {
        IGasHandler handler = handler(neighbor, side);
        if (handler == null) return false;
        // 先确认注册名能解析成真实气体再取，避免「取出来了却放不回去」把气体直接丢掉。
        for (LoliGasStorage.Entry entry : LoliGasStorage.listEntries(loli)) {
            Gas gas = byKey(entry.gasId());
            if (gas == null) continue;
            long want = Math.min(clampAmount(entry.amount()), Math.max(0, amount));
            if (want <= 0L) continue;
            long taken = LoliGasStorage.extract(loli, entry.gasId(), want);
            if (taken <= 0L) continue;
            GasStack leftover = handler.insertChemical(new GasStack(gas, taken), Action.EXECUTE);
            if (leftover != null && !leftover.isEmpty()) {
                LoliGasStorage.insert(loli, entry.gasId(), leftover.getAmount());
            }
            return true;
        }
        return false;
    }
}
