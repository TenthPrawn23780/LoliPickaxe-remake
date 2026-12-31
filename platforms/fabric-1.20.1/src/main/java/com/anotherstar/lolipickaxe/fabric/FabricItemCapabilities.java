package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;

/** Fabric 无 Forge 能力系统：能量以 {@link com.anotherstar.lolipickaxe.compat.InfiniteEnergy} 单例透传。 */
public final class FabricItemCapabilities implements ItemCapabilities {

    public static final FabricItemCapabilities INSTANCE = new FabricItemCapabilities();

    private FabricItemCapabilities() {}

    @Override
    public Object energyProvider(net.minecraft.world.item.ItemStack stack) {
        // 只有阶乘集合≥4 才暴露无限能量；否则返回 null（能力不存在）。
        if (stack == null || stack.isEmpty()
                || com.anotherstar.lolipickaxe.core.Factorial.level(stack) < 4) return null;
        return com.anotherstar.lolipickaxe.compat.InfiniteEnergy.provider();
    }
}
