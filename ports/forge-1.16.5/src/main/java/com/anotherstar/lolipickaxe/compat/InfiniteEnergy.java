package com.anotherstar.lolipickaxe.compat;

import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.CapabilityEnergy;
import net.minecraftforge.energy.IEnergyStorage;

import javax.annotation.Nullable;

/**
 * 无限 Forge Energy 能力的 1.16.5 适配版。
 *
 * <p>1.16.5 没有 ForgeCapabilities 常量，改用 CapabilityEnergy.ENERGY；
 * 其余语义与主工程完全一致（容量恒为 Integer.MAX_VALUE，可收可发）。</p>
 */
public final class InfiniteEnergy implements IEnergyStorage, ICapabilityProvider {

    public static final InfiniteEnergy INSTANCE = new InfiniteEnergy();
    private static final LazyOptional<IEnergyStorage> OPTIONAL = LazyOptional.of(() -> INSTANCE);

    private InfiniteEnergy() {}

    @Override public int receiveEnergy(int maxReceive, boolean simulate) { return Math.max(0, maxReceive); }
    @Override public int extractEnergy(int maxExtract, boolean simulate) { return Math.max(0, maxExtract); }
    @Override public int getEnergyStored() { return Integer.MAX_VALUE; }
    @Override public int getMaxEnergyStored() { return Integer.MAX_VALUE; }
    @Override public boolean canExtract() { return true; }
    @Override public boolean canReceive() { return true; }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable net.minecraft.util.Direction side) {
        return capability == CapabilityEnergy.ENERGY ? OPTIONAL.cast() : LazyOptional.empty();
    }

    public static ICapabilityProvider provider() {
        return INSTANCE;
    }

    /** 供物品能力初始化使用；忽略 NBT。 */
    public static ICapabilityProvider init(net.minecraft.nbt.CompoundNBT nbt) {
        return INSTANCE;
    }
}
