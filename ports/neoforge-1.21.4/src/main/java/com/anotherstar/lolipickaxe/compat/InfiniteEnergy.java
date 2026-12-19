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

    public static final InfiniteEnergy INSTANCE = new InfiniteEnergy(net.minecraft.world.item.ItemStack.EMPTY);
    private final net.minecraft.world.item.ItemStack stack;

    private InfiniteEnergy(net.minecraft.world.item.ItemStack stack) { this.stack = stack; }

    /** 只有阶乘集合 ≥ 4 级的萝莉才提供无限能量；否则空能力（0/不可收发）。 */
    private boolean active() {
        return !stack.isEmpty() && com.anotherstar.lolipickaxe.core.Factorial.level(stack) >= 4;
    }

    /** 按物品栈创建能量能力实例（带阶乘门槛）。 */
    public static InfiniteEnergy provider(net.minecraft.world.item.ItemStack stack) {
        return new InfiniteEnergy(stack);
    }

    @Override public int receiveEnergy(int maxReceive, boolean simulate) { return active() ? Math.max(0, maxReceive) : 0; }
    @Override public int extractEnergy(int maxExtract, boolean simulate) { return active() ? Math.max(0, maxExtract) : 0; }
    @Override public int getEnergyStored() { return active() ? Integer.MAX_VALUE : 0; }
    @Override public int getMaxEnergyStored() { return active() ? Integer.MAX_VALUE : 0; }
    @Override public boolean canExtract() { return active(); }
    @Override public boolean canReceive() { return active(); }

    /**
     * 由入口挂到 mod 总线：把无限能量挂到两把萝莉镐上。
     * 能力实例仍从共享层的 {@code ItemCapabilitiesHolder} 取，平台差异只留在本类。
     */
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.EnergyStorage.ITEM,
                (stack, context) -> {
                    Object provider = com.anotherstar.lolipickaxe.api.ItemCapabilitiesHolder.energyProvider(stack);
                    // 没有达到阶乘≥4 时返回 null，能力不暴露，避免被当成无限能量源。
                    if (provider instanceof IEnergyStorage storage && storage.canReceive()) return storage;
                    return null;
                },
                com.anotherstar.lolipickaxe.registry.ModItems.SMALL_LOLI_PICKAXE.get(),
                com.anotherstar.lolipickaxe.registry.ModItems.LOLI_PICKAXE.get());
    }
}
