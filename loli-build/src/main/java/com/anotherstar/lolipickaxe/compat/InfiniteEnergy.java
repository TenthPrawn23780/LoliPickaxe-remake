package com.anotherstar.lolipickaxe.compat;

import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.Nullable;

/** 萝莉物品的无限 Forge 能量能力；Mekanism 等模组会按 Forge Energy 读取。 */
public final class InfiniteEnergy implements IEnergyStorage, ICapabilityProvider {

    public static final InfiniteEnergy INSTANCE = new InfiniteEnergy(net.minecraft.world.item.ItemStack.EMPTY);
    private final net.minecraft.world.item.ItemStack stack;

    private InfiniteEnergy(net.minecraft.world.item.ItemStack stack) { this.stack = stack; }

    /** 只有阶乘集合 ≥ 4 级的萝莉才提供无限能量；否则空能力（0/不可收发）。 */
    private boolean active() {
        return !stack.isEmpty() && com.anotherstar.lolipickaxe.core.Factorial.level(stack) >= 4;
    }

    @Override public int receiveEnergy(int maxReceive, boolean simulate) { return active() ? Math.max(0, maxReceive) : 0; }
    @Override public int extractEnergy(int maxExtract, boolean simulate) { return active() ? Math.max(0, maxExtract) : 0; }
    @Override public int getEnergyStored() { return active() ? Integer.MAX_VALUE : 0; }
    @Override public int getMaxEnergyStored() { return active() ? Integer.MAX_VALUE : 0; }
    @Override public boolean canExtract() { return active(); }
    @Override public boolean canReceive() { return active(); }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        // 没有达到阶乘≥4 时连能力本身都不暴露，避免其它模组仅凭能力存在就当作无限能量源。
        if (!active()) return LazyOptional.empty();
        return capability == ForgeCapabilities.ENERGY ? LazyOptional.of(() -> this).cast() : LazyOptional.empty();
    }

    public static ICapabilityProvider provider(net.minecraft.world.item.ItemStack stack) {
        return new InfiniteEnergy(stack);
    }

    /** 供物品能力初始化使用；忽略 NBT。 */
    public static ICapabilityProvider init(CompoundTag nbt) {
        return INSTANCE;
    }
}
