package com.anotherstar.lolipickaxe.fabric;

import com.anotherstar.lolipickaxe.api.ItemCapabilities;

/** Fabric 无 Forge 能力系统，能量功能降级为不存在（不影响其它功能）。 */
public final class FabricItemCapabilities implements ItemCapabilities {

    public static final FabricItemCapabilities INSTANCE = new FabricItemCapabilities();

    private FabricItemCapabilities() {}

    @Override public Object energyProvider(net.minecraft.world.item.ItemStack stack) { return null; }
}
