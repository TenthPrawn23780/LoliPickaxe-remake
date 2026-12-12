package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;

/** Fabric 无 Forge 能力系统：能量以 {@link com.anotherstar.lolipickaxe.compat.InfiniteEnergy} 单例透传。 */
public final class FabricItemCapabilities implements ItemCapabilities {

    public static final FabricItemCapabilities INSTANCE = new FabricItemCapabilities();

    private FabricItemCapabilities() {}

    @Override
    public Object energyProvider(net.minecraft.world.item.ItemStack stack) {
        return com.anotherstar.lolipickaxe.compat.InfiniteEnergy.provider();
    }
}
