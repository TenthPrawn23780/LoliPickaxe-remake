package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ICapabilityProvider;

/** Forge 实现：无限 Forge Energy 能力。 */
public final class ForgeItemCapabilities implements ItemCapabilities {

    public static final ForgeItemCapabilities INSTANCE = new ForgeItemCapabilities();

    private ForgeItemCapabilities() {}

    @Override
    public ICapabilityProvider energyProvider(ItemStack stack) {
        return com.anotherstar.lolipickaxe.compat.InfiniteEnergy.provider(stack);
    }
}
