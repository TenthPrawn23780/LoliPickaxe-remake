package com.anotherstar.lolipickaxe.api.neoforge;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;
import net.minecraft.world.item.ItemStack;

/**
 * NeoForge 能力实现：萝莉物品的无限能量储存。
 *
 * <p>NeoForge 1.21 没有 {@code Item.initCapabilities} 钩子，能力统一在
 * {@code RegisterCapabilitiesEvent} 里注册（见 {@code compat/InfiniteEnergy}）。
 * 这里只负责把共享层要的能力实例交出去，具体注册时机由平台层决定。</p>
 */
public final class NeoForgeItemCapabilities implements ItemCapabilities {

    public static final NeoForgeItemCapabilities INSTANCE = new NeoForgeItemCapabilities();

    private NeoForgeItemCapabilities() {}

    @Override
    public Object energyProvider(ItemStack stack) {
        return com.anotherstar.lolipickaxe.compat.InfiniteEnergy.provider(stack);
    }
}
