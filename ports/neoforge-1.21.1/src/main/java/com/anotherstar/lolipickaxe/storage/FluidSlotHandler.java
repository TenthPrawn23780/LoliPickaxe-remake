package com.anotherstar.lolipickaxe.storage;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

import java.math.BigInteger;

/**
 * 把储物室里“某一种液体”包装成标准 IFluidHandler。
 * 储存格式不变，仍然写回萝莉 NBT；这样任何 IFluidHandlerItem 容器都能通过 FluidUtil 交互。
 */
public final class FluidSlotHandler implements IFluidHandler {

    private final ItemStack pickaxe;
    private final Fluid fluid;

    public FluidSlotHandler(ItemStack pickaxe, Fluid fluid) {
        this.pickaxe = pickaxe;
        this.fluid = fluid;
    }

    @Override public int getTanks() { return 1; }

    @Override
    public FluidStack getFluidInTank(int tank) {
        BigInteger amount = LoliFluidStorage.amount(pickaxe, fluid);
        int value = amount.min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
        return value <= 0 ? FluidStack.EMPTY : new FluidStack(fluid, value);
    }

    @Override public int getTankCapacity(int tank) { return LoliFluidContainer.capacity(); }

    public int storedAmount() {
        return LoliFluidStorage.amount(pickaxe, fluid)
                .min(BigInteger.valueOf(Integer.MAX_VALUE)).intValue();
    }

    public int space() { return Math.max(0, getTankCapacity(0) - storedAmount()); }

    @Override
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && stack.getFluid() == fluid;
    }

    @Override
    public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || resource.getFluid() != fluid) return 0;
        BigInteger current = LoliFluidStorage.amount(pickaxe, fluid);
        BigInteger space = BigInteger.valueOf(getTankCapacity(0)).subtract(current);
        if (space.signum() <= 0) return 0;
        int move = resource.getAmount() < space.intValue() ? resource.getAmount() : space.intValue();
        if (move <= 0) return 0;
        if (action.execute()) {
            LoliFluidStorage.insert(pickaxe, new FluidStack(fluid, move), BigInteger.valueOf(move));
        }
        return move;
    }

    @Override
    public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || resource.getFluid() != fluid) return FluidStack.EMPTY;
        return drain(resource.getAmount(), action);
    }

    @Override
    public FluidStack drain(int maxDrain, FluidAction action) {
        if (maxDrain <= 0) return FluidStack.EMPTY;
        BigInteger current = LoliFluidStorage.amount(pickaxe, fluid);
        int take = current.min(BigInteger.valueOf(maxDrain)).intValue();
        if (take <= 0) return FluidStack.EMPTY;
        if (action.execute()) {
            return LoliFluidStorage.extract(pickaxe, fluid, BigInteger.valueOf(take));
        }
        return new FluidStack(fluid, take);
    }
}
