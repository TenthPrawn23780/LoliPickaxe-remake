package com.anotherstar.lolipickaxe.storage;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraftforge.fluids.FluidStack;

import java.math.BigInteger;

/**
 * 把储物室里“某一种液体”包装成标准流体槽。
 *
 * <p>1.20.1 的实现 implements {@code IFluidHandler}，由 Forge 的 {@code FluidUtil} 驱动；
 * Fabric 没有 Forge 的流体能力系统（也没有 FluidUtil），因此这里保留完全相同的
 * 容量 / 存量 / 注入 / 抽取语义，由菜单里的容器交互逻辑直接调用。储存格式不变，
 * 仍然写回萝莉 NBT（{@link LoliFluidStorage}）。</p>
 */
public final class FluidSlotHandler {

    private final ItemStack pickaxe;
    private final Fluid fluid;

    public FluidSlotHandler(ItemStack pickaxe, Fluid fluid) {
        this.pickaxe = pickaxe;
        this.fluid = fluid;
    }

    public int getTanks() { return 1; }

    public FluidStack getFluidInTank(int tank) {
        BigInteger amount = LoliFluidStorage.amount(pickaxe, fluid);
        int value = amount.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        return value <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, value);
    }

    public int getTankCapacity(int tank) { return LoliFluidContainer.capacity(); }

    public int storedAmount() {
        return LoliFluidStorage.amount(pickaxe, fluid)
                .min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

    public int space() { return Math.max(0, getTankCapacity(0) - storedAmount()); }

    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == fluid;
    }

    /** 注入液体，返回实际接收量（等价 IFluidHandler#fill 的 execute=true）。 */
    public int fill(FluidStack resource) {
        if (resource.isEmpty() || resource.getFluid() != fluid) return 0;
        BigInteger current = LoliFluidStorage.amount(pickaxe, fluid);
        BigInteger space = BigInteger.valueOf(getTankCapacity(0)).subtract(current);
        if (space.signum() <= 0) return 0;
        int move = resource.getAmount() < space.intValue() ? resource.getAmount() : space.intValue();
        if (move <= 0) return 0;
        LoliFluidStorage.insert(pickaxe, new FluidStack(fluid, move), BigInteger.valueOf(move));
        return move;
    }

    public FluidStack drain(FluidStack resource) {
        if (resource.isEmpty() || resource.getFluid() != fluid) return FluidStack.EMPTY;
        return drain(resource.getAmount());
    }

    /** 抽取液体，返回实际抽到的（等价 IFluidHandler#drain 的 execute=true）。 */
    public FluidStack drain(int maxDrain) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        BigInteger current = LoliFluidStorage.amount(pickaxe, fluid);
        int take = current.min(BigInteger.valueOf(maxDrain)).intValue();
        if (take <= 0) return FluidStack.EMPTY;
        return LoliFluidStorage.extract(pickaxe, fluid, BigInteger.valueOf(take));
    }
}
