package com.anotherstar.lolipickaxe.storage;

import net.fabricmc.fabric.api.transfer.v1.fluid.FluidVariant;
import net.fabricmc.fabric.api.transfer.v1.fluid.base.SingleFluidStorage;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.math.BigInteger;

/**
 * 把储物室里“某一种液体”包装成 Fabric Transfer API 的标准 {@link SingleFluidStorage}。
 * 储存格式不变，仍然写回萝莉 NBT；这样任何基于 FluidStorage 的管道/容器都能交互。
 */
public final class FluidSlotHandler extends SingleFluidStorage {

    private final ItemStack pickaxe;
    private final Fluid fluid;

    public FluidSlotHandler(ItemStack pickaxe, Fluid fluid) {
        this.pickaxe = pickaxe;
        this.fluid = fluid;
        // SingleVariantStorage 在父类构造时用 blank 初始化，这里补上真实变体与当前存量。
        this.variant = FluidVariant.of(fluid);
        this.amount = LoliFluidStorage.amount(pickaxe, fluid)
                .min(BigInteger.valueOf(LoliFluidContainer.capacity()))
                .longValue();
    }

    @Override
    protected long getCapacity(FluidVariant variant) {
        return LoliFluidContainer.capacity();
    }

    @Override
    protected boolean canInsert(FluidVariant variant) {
        return variant.isOf(fluid);
    }

    @Override
    protected boolean canExtract(FluidVariant variant) {
        return variant.isOf(fluid);
    }

    /** 事务提交后把内存里的量差写回萝莉 NBT。 */
    @Override
    protected void onFinalCommit() {
        BigInteger target = BigInteger.valueOf(amount);
        BigInteger current = LoliFluidStorage.amount(pickaxe, fluid);
        int compare = target.compareTo(current);
        if (compare > 0) {
            BigInteger delta = target.subtract(current);
            int chunk = delta.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
            LoliFluidStorage.insert(pickaxe,
                    new net.minecraftforge.fluids.FluidStack(fluid, chunk), delta);
        } else if (compare < 0) {
            LoliFluidStorage.extract(pickaxe, fluid, current.subtract(target));
        }
    }

    public int storedAmount() {
        return (int) Math.min(amount, Integer.MAX_VALUE);
    }

    public int space() {
        return Math.max(0, LoliFluidContainer.capacity() - storedAmount());
    }
}
