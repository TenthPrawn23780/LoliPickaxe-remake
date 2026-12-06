package com.anotherstar.lolipickaxe.api.forge;

import com.anotherstar.lolipickaxe.api.LinkTransferBridge;
import com.anotherstar.lolipickaxe.storage.LoliFluidStorage;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;

/** Forge 链接方块传输实现：把所有 ForgeCapabilities 访问集中在这里。 */
public final class ForgeLinkTransferBridge implements LinkTransferBridge {

    public static final ForgeLinkTransferBridge INSTANCE = new ForgeLinkTransferBridge();

    private ForgeLinkTransferBridge() {}

    @Override
    public ItemStack extractItems(BlockEntity neighbor, Direction side, int count) {
        net.minecraftforge.common.util.LazyOptional<net.minecraftforge.items.IItemHandler> holder = neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, side);
        return holder.map(handler -> {
            for (int slot = 0; slot < handler.getSlots(); slot++) {
                ItemStack simulated = handler.extractItem(slot, count, true);
                if (!simulated.isEmpty()) return handler.extractItem(slot, simulated.getCount(), false);
            }
            return ItemStack.EMPTY;
        }).orElse(ItemStack.EMPTY);
    }

    @Override
    public ItemStack insertItem(BlockEntity neighbor, Direction side, ItemStack stack) {
        net.minecraftforge.common.util.LazyOptional<net.minecraftforge.items.IItemHandler> holder = neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, side);
        return holder.map(handler -> {
            ItemStack rest = stack.copy();
            for (int slot = 0; slot < handler.getSlots() && !rest.isEmpty(); slot++) {
                rest = handler.insertItem(slot, rest, false);
            }
            return rest;
        }).orElse(stack);
    }

    @Override
    public long extractFluid(BlockEntity neighbor, Direction side, String fluidId, int count) {
        net.minecraftforge.common.util.LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> holder = neighbor.getCapability(ForgeCapabilities.FLUID_HANDLER, side);
        return holder.map(handler -> {
            FluidStack simulated = handler.drain(count, IFluidHandler.FluidAction.SIMULATE);
            if (simulated.isEmpty()) return 0L;
            FluidStack drained = handler.drain(simulated.copy(), IFluidHandler.FluidAction.EXECUTE);
            return drained == null ? 0L : drained.getAmount();
        }).orElse(0L);
    }

    @Override
    public int insertFluid(BlockEntity neighbor, Direction side, String fluidId, int amount) {
        net.minecraftforge.common.util.LazyOptional<net.minecraftforge.fluids.capability.IFluidHandler> holder = neighbor.getCapability(ForgeCapabilities.FLUID_HANDLER, side);
        return holder.map(handler -> {
            net.minecraft.world.level.material.Fluid fluid = LoliFluidStorage.byKey(fluidId);
            if (fluid == null) return 0;
            return handler.fill(new FluidStack(fluid, amount), IFluidHandler.FluidAction.EXECUTE);
        }).orElse(0);
    }

    @Override
    public boolean receiveEnergy(BlockEntity neighbor, Direction side, int amount) {
        net.minecraftforge.common.util.LazyOptional<net.minecraftforge.energy.IEnergyStorage> holder = neighbor.getCapability(ForgeCapabilities.ENERGY, side);
        return holder.map(energy -> {
            energy.receiveEnergy(amount, false);
            return true;
        }).orElse(false);
    }
}
