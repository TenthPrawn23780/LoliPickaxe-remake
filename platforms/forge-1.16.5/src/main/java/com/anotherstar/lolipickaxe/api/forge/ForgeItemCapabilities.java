package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

/** Forge 实现：本版本没有任何外部能量前置，不注册 Forge Energy 能力。 */
public final class ForgeItemCapabilities implements ItemCapabilities {

    public static final ForgeItemCapabilities INSTANCE = new ForgeItemCapabilities();

    private ForgeItemCapabilities() {}

    @Override
    public ICapabilityProvider energyProvider(ItemStack stack) {
        return null;
    }
}
