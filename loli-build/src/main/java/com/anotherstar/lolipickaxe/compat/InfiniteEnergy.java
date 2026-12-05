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
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        return capability == ForgeCapabilities.ENERGY ? OPTIONAL.cast() : LazyOptional.empty();
    }

    public static ICapabilityProvider provider() {
        return INSTANCE;
    }

    /** 供物品能力初始化使用；忽略 NBT。 */
    public static ICapabilityProvider init(CompoundTag nbt) {
        return INSTANCE;
    }
}
