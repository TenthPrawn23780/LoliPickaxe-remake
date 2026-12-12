package com.anotherstar.lolipickaxe.compat;

import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 萝莉物品的无限能量能力；Mekanism 等模组会按 NeoForge Energy 读取。
 *
 * <p>NeoForge 1.21 没有 {@code Item.initCapabilities} 钩子，能力必须在
 * {@link RegisterCapabilitiesEvent} 里注册到具体物品上，因此本类同时充当
 * 「能力实现」与「注册入口」。</p>
 */
public final class InfiniteEnergy implements IEnergyStorage {

    public static final InfiniteEnergy INSTANCE = new InfiniteEnergy();

    private InfiniteEnergy() {}

    @Override public int receiveEnergy(int maxReceive, boolean simulate) { return Math.max(0, maxReceive); }
    @Override public int extractEnergy(int maxExtract, boolean simulate) { return Math.max(0, maxExtract); }
    @Override public int getEnergyStored() { return Integer.MAX_VALUE; }
    @Override public int getMaxEnergyStored() { return Integer.MAX_VALUE; }
    @Override public boolean canExtract() { return true; }
    @Override public boolean canReceive() { return true; }

    /**
     * 由入口挂到 mod 总线：把无限能量挂到两把萝莉镐上。
     * 能力实例仍从共享层的 {@code ItemCapabilitiesHolder} 取，平台差异只留在本类。
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> (IEnergyStorage)
                        com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.energyProvider(stack),
                com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get(),
                com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get());
    }
}
